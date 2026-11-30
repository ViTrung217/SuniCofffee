package vn.sunicoffee.chat;

import com.fasterxml.jackson.databind.JsonNode;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.*;

/** Public searches only. API keys and account/order data are never part of the query. */
@Component
public class TavilyClient {
    public record Source(String id, String title, String url, String content) {}
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(TavilyClient.class);
    private final RestClient client;
    private final String key;

    @Autowired public TavilyClient(@Value("${app.chat.tavily-api-key:}") String key) {
        this(key, builder());
    }
    TavilyClient(String key, RestClient.Builder builder) {
        this.key = key.strip();
        client = builder.baseUrl("https://api.tavily.com").build();
    }
    private static RestClient.Builder builder() {
        var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).followRedirects(HttpClient.Redirect.NEVER).build();
        var factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(10));
        return RestClient.builder().requestFactory(factory);
    }
    public boolean ready() { return !key.isBlank(); }

    public List<Source> search(String query) {
        if (!ChatPrivacy.publicResearch(query)) throw new GeminiClient.Unavailable(GeminiClient.Failure.INVALID_REQUEST);
        if (!ready()) throw new GeminiClient.Unavailable(GeminiClient.Failure.NOT_CONFIGURED);
        for (int attempt = 0; ; attempt++) {
            try {
                onRequestAttempt();
                var root = client.post().uri("/search").header("Authorization", "Bearer " + key)
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .body(Map.of("query", query, "search_depth", "basic", "max_results", 3,
                        "auto_parameters", false, "include_answer", false, "include_raw_content", false))
                    .retrieve().body(JsonNode.class);
                if (root == null || !root.path("results").isArray()) throw new GeminiClient.Unavailable(GeminiClient.Failure.INVALID_RESPONSE);
                onSearchResponse(query, root);
                var sources = new ArrayList<Source>();
                var seen = new HashSet<String>();
                for (var result : root.path("results")) {
                    String url = result.path("url").asText(), title = result.path("title").asText(), content = result.path("content").asText();
                    if (!GroundedAnswer.safeUrl(url) || title.isBlank() || title.length() > 500 || content.isBlank() || !seen.add(url)) continue;
                    sources.add(new Source("T" + (sources.size()+1), title, url, content.substring(0, Math.min(content.length(), 4000))));
                    if (sources.size() == 3) break;
                }
                return List.copyOf(sources);
            } catch (RestClientResponseException ex) {
                int status = ex.getStatusCode().value();
                long delay = GeminiClient.retryDelayMillis(ex.getResponseHeaders() == null ? null : ex.getResponseHeaders().getFirst("Retry-After"));
                if (attempt == 0 && Set.of(500, 502, 503, 504).contains(status) && delay >= 0) {
                    pauseBeforeRetry(delay); continue;
                }
                var failure = switch (status) {
                    case 401, 403 -> GeminiClient.Failure.KEY_REJECTED;
                    case 429, 432, 433 -> GeminiClient.Failure.QUOTA_EXCEEDED;
                    case 503, 434 -> GeminiClient.Failure.BUSY;
                    case 504 -> GeminiClient.Failure.TIMEOUT;
                    case 400, 422 -> GeminiClient.Failure.INVALID_REQUEST;
                    default -> GeminiClient.Failure.PROVIDER_ERROR;
                };
                log.warn("Tavily request failed: code={}, http={}", failure, status);
                throw new GeminiClient.Unavailable(failure);
            } catch (ResourceAccessException ex) {
                if (attempt == 0 && GeminiClient.retryableNetwork(ex)) { pauseBeforeRetry(GeminiClient.retryDelayMillis(null)); continue; }
                var failure = GeminiClient.networkFailure(ex);
                log.warn("Tavily request failed: code={}, cause={}", failure, ex.getMostSpecificCause().getClass().getSimpleName());
                throw new GeminiClient.Unavailable(failure);
            } catch (GeminiClient.Unavailable ex) { throw ex; }
            catch (RestClientException ex) { throw new GeminiClient.Unavailable(GeminiClient.Failure.INVALID_RESPONSE); }
        }
    }
    protected void pauseBeforeRetry(long millis) {
        try { Thread.sleep(millis); }
        catch (InterruptedException ex) { Thread.currentThread().interrupt(); throw new GeminiClient.Unavailable(GeminiClient.Failure.NETWORK); }
    }
    protected void onRequestAttempt() {}
    protected void onSearchResponse(String query, JsonNode response) {}
}
