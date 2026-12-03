package vn.sunicoffee.chat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.Semaphore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class DeepSeekClient {
    public record Answer(String status, String answer, List<String> knowledgeIds) {}
    public static final String MODEL = "deepseek-v4.1-flash-官方";
    public enum Failure { NOT_CONFIGURED, BUSY, INVALID_REQUEST, KEY_REJECTED, MODEL_UNAVAILABLE, QUOTA_EXCEEDED, TIMEOUT, NETWORK, INVALID_RESPONSE, PROVIDER_ERROR }
    public static class Unavailable extends RuntimeException {
        private final Failure failure;
        public Unavailable() { this(Failure.PROVIDER_ERROR); }
        public Unavailable(Failure failure) { super("VSLLM unavailable"); this.failure = failure; }
        public Failure failure() { return failure; }
    }
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(DeepSeekClient.class);
    private final RestClient client;
    private final ObjectMapper mapper;
    private final String apiKey;
    private final boolean enabled;
    private final String instructions;
    private final Semaphore capacity = new Semaphore(4);
    @Autowired
    public DeepSeekClient(ObjectMapper mapper, @Value("${app.chat.enabled:true}") boolean enabled,
            @Value("${VSLLM_API_KEY:}") String key) throws java.io.IOException {
        this(mapper, enabled, key, builder());
    }
    DeepSeekClient(ObjectMapper mapper, boolean enabled, String key, RestClient.Builder builder) throws java.io.IOException {
        this.mapper = mapper; this.enabled = enabled; this.apiKey = key.strip();
        client = builder.baseUrl("https://vsllm.cc").build();
        instructions = new ClassPathResource("chat/system-prompt.txt").getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
    }
    private static RestClient.Builder builder() {
        var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).followRedirects(HttpClient.Redirect.NEVER).build();
        var factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(18));
        return RestClient.builder().requestFactory(factory);
    }
    public boolean ready() { return enabled && !apiKey.isBlank(); }
    public Answer answer(String question, List<KnowledgeBase.Entry> context) {
        return answer(question, context, List.of());
    }
    public Answer answer(String question, List<KnowledgeBase.Entry> context, List<ChatConversation.Turn> history) {
        return execute("CHAT", () -> {
            String input = mapper.writeValueAsString(Map.of("question", question, "history", history,
                "knownNeeds", AdviceNeeds.from(history, question), "knowledge", context));
            var body = Map.of("model", MODEL, "stream", false, "max_tokens", 2048,
                "messages", List.of(Map.of("role", "system", "content", instructions),
                    Map.of("role", "user", "content", input)));
            String raw = generate(body);
            if (raw == null || raw.length() > 100_000) throw new Unavailable(Failure.INVALID_RESPONSE);
            var choice = mapper.readTree(raw).path("choices").path(0);
            var content = choice.path("message").path("content");
            if (!choice.path("finish_reason").asText().equals("stop") || !content.isTextual()
                    || content.asText().isBlank() || content.asText().length() > 30_000)
                throw new Unavailable(Failure.INVALID_RESPONSE);
            // The model is asked for this JSON envelope in the system message. No tools or web requests.
            Answer result = mapper.readValue(content.asText(), Answer.class);
            if (result.answer() == null || result.answer().isBlank() || result.answer().length() > 6000
                    || result.knowledgeIds() == null || result.status() == null
                    || !Set.of("ANSWER", "CLARIFY", "INSUFFICIENT", "OUT_OF_SCOPE").contains(result.status()))
                throw new Unavailable(Failure.INVALID_RESPONSE);
            Set<String> allowed = new HashSet<>(); context.forEach(e -> allowed.add(e.id()));
            if (result.knowledgeIds().size() > context.size() || !allowed.containsAll(result.knowledgeIds()))
                throw new Unavailable(Failure.INVALID_RESPONSE);
            // General coffee knowledge may have no citation. Never fabricate a source URL.
            if (result.answer().matches("(?is).*(https?://|www\\.).*")) throw new Unavailable(Failure.INVALID_RESPONSE);
            return result;
        });
    }

    @FunctionalInterface private interface Request<T> { T run() throws Exception; }
    private <T> T execute(String stage, Request<T> request) {
        if (!ready()) throw new Unavailable(Failure.NOT_CONFIGURED);
        if (!capacity.tryAcquire()) throw new Unavailable(Failure.BUSY);
        try {
            return request.run();
        } catch (org.springframework.web.client.RestClientResponseException ex) {
            int status = ex.getStatusCode().value();
            Failure failure = switch (status) {
                case 400, 422 -> Failure.INVALID_REQUEST;
                case 401, 403 -> Failure.KEY_REJECTED;
                case 404 -> Failure.MODEL_UNAVAILABLE;
                case 429 -> Failure.QUOTA_EXCEEDED;
                case 503 -> Failure.BUSY;
                case 504 -> Failure.TIMEOUT;
                default -> Failure.PROVIDER_ERROR;
            };
            // Only our fixed codes and HTTP status: no upstream body, prompt, headers or exception.
            log.warn("VSLLM request failed: stage={}, code={}, http={}", stage, failure, status);
            throw new Unavailable(failure);
        } catch (org.springframework.web.client.ResourceAccessException ex) {
            Failure failure = networkFailure(ex);
            // Class names only: exception messages can contain URLs or provider details.
            log.warn("VSLLM request failed: stage={}, code={}, cause={}", stage, failure, ex.getMostSpecificCause().getClass().getSimpleName());
            throw new Unavailable(failure);
        } catch (Unavailable ex) {
            log.warn("VSLLM request failed: stage={}, code={}", stage, ex.failure());
            throw ex;
        } catch (Exception ex) {
            log.warn("VSLLM request failed: stage={}, code=INVALID_RESPONSE", stage);
            throw new Unavailable(Failure.INVALID_RESPONSE);
        } finally { capacity.release(); }
    }

    static Failure networkFailure(org.springframework.web.client.ResourceAccessException ex) {
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            if (cause instanceof java.net.http.HttpTimeoutException || cause instanceof java.net.SocketTimeoutException
                    || cause instanceof java.util.concurrent.TimeoutException) return Failure.TIMEOUT;
        }
        return Failure.NETWORK;
    }

    static boolean retryableNetwork(org.springframework.web.client.ResourceAccessException ex) {
        if (Thread.currentThread().isInterrupted()) return false;
        boolean transientFailure = false;
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            if (cause instanceof javax.net.ssl.SSLException || cause instanceof InterruptedException) return false;
            if (cause instanceof java.net.http.HttpTimeoutException || cause instanceof java.net.SocketException
                    || cause instanceof java.net.SocketTimeoutException || cause instanceof java.io.EOFException
                    || cause instanceof java.util.concurrent.TimeoutException) transientFailure = true;
        }
        return transientFailure;
    }

    /** At most two attempts within a 28s network budget (18s per attempt). Never retry quota, auth, TLS or invalid output. */
    private String generate(Object body) {
        long start = nanoTime();
        for (int attempt=0; ; attempt++) {
            try {
                onRequestAttempt();
                return client.post().uri("/v1/chat/completions")
                    .header("Authorization", "Bearer " + apiKey).contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .body(body).retrieve().body(String.class);
            } catch (org.springframework.web.client.RestClientResponseException ex) {
                if (attempt != 0 || !ex.getStatusCode().is5xxServerError()) throw ex;
                // Do not retry before a longer provider cooldown or keep the browser waiting for it.
                String retryAfter = ex.getResponseHeaders() == null ? null : ex.getResponseHeaders().getFirst("Retry-After");
                long delay = retryDelayMillis(retryAfter);
                if (delay < 0 || !canRetry(start, delay)) throw ex;
                log.info("VSLLM retry: http={}, attempt=2, elapsed_ms={}", ex.getStatusCode().value(), (System.nanoTime()-start)/1_000_000);
                pauseBeforeRetry(delay);
            } catch (org.springframework.web.client.ResourceAccessException ex) {
                long delay = retryDelayMillis(null);
                if (attempt != 0 || !retryableNetwork(ex) || !canRetry(start, delay)) throw ex;
                log.info("VSLLM retry: reason={}, cause={}, attempt=2, elapsed_ms={}", networkFailure(ex),
                    ex.getMostSpecificCause().getClass().getSimpleName(), (System.nanoTime()-start)/1_000_000);
                pauseBeforeRetry(delay);
            }
        }
    }

    protected long nanoTime() { return System.nanoTime(); }
    private boolean canRetry(long start, long delay) {
        return (nanoTime() - start) / 1_000_000 + delay + 18_000 <= 28_000;
    }

    static long retryDelayMillis(String retryAfter) {
        long delay = java.util.concurrent.ThreadLocalRandom.current().nextLong(500, 1001);
        if (retryAfter == null) return delay;
        try {
            long seconds = Long.parseLong(retryAfter.strip());
            return seconds >= 0 && seconds <= 2 ? Math.max(delay, seconds * 1000) : -1;
        } catch (NumberFormatException ex) {
            // HTTP-date cooldowns are deliberately not shortened to our local backoff.
            return -1;
        }
    }

    protected void pauseBeforeRetry(long millis) {
        try { Thread.sleep(millis); }
        catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new Unavailable(Failure.NETWORK);
        }
    }

    /** No-op observer used by the isolated evaluation runner; never contains request data. */
    protected void onRequestAttempt() {}
}
