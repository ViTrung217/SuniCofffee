package vn.sunicoffee.chat;

import com.fasterxml.jackson.databind.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.test.util.ReflectionTestUtils;
import static org.assertj.core.api.Assertions.*;

/** One run per frozen case, real keyed Tavily + Gemini; no access to operational repositories. */
@EnabledIfSystemProperty(named="chatbot.eval.v3.live", matches="true")
class ChatbotEvaluationV3IT {
    static final ObjectMapper MAPPER = new ObjectMapper();
    static final Path BASE = Path.of("evaluation/chatbot/v3");
    static String sha(Path path) throws Exception { return ChatbotEvaluationV2IT.sha256(path); }

    @Test void collectThirtyResponses() throws Exception {
        for (String verifier : List.of("scripts/verify-chatbot-baseline.py", "scripts/verify-chatbot-v2.py", "scripts/verify-chatbot-v3.py"))
            assertThat(new ProcessBuilder("python3", verifier).inheritIO().start().waitFor()).as(verifier).isZero();
        var config = new Properties();
        for (String name : List.of(".runtime/chatbot.properties", ".runtime/tavily.properties"))
            if (Files.exists(Path.of(name))) try (var reader = Files.newBufferedReader(Path.of(name))) { config.load(reader); }
        String geminiKey = System.getenv().getOrDefault("GEMINI_API_KEY", config.getProperty("app.chat.gemini-api-key", ""));
        String tavilyKey = System.getenv().getOrDefault("TAVILY_API_KEY", config.getProperty("app.chat.tavily-api-key", ""));
        assertThat(geminiKey.isBlank() || tavilyKey.isBlank()).as("Both keys must be configured locally").isFalse();
        var tavily = new RecordedTavily(tavilyKey);
        var gemini = new RecordedGemini(geminiKey, tavily);
        ReflectionTestUtils.setField(gemini, "webSearchEnabled", true);
        var knowledge = new KnowledgeBase(MAPPER);
        var cases = MAPPER.readTree(BASE.resolve("questions.json").toFile()).path("cases");
        var fixture = MAPPER.readTree(BASE.resolve("fixtures.json").toFile());
        Path output = Path.of(System.getProperty("chatbot.eval.output", "evaluation/results/2026-11-30-v3"));
        assertThat(Files.exists(output)).as("Never overwrite a previous run").isFalse();
        var dirty = new ProcessBuilder("git", "status", "--porcelain", "--", "src/main", "src/test/java/vn/sunicoffee/chat/ChatbotEvaluationV3IT.java", "evaluation/chatbot/v3", "scripts/verify-chatbot-v3.py").start();
        assertThat(new String(dirty.getInputStream().readAllBytes()).strip()).as("Commit definition and application before collecting").isEmpty();
        assertThat(dirty.waitFor()).isZero();
        Files.createDirectories(output);
        var git = new ProcessBuilder("git", "rev-parse", "HEAD").start();
        String commit = new String(git.getInputStream().readAllBytes()).strip(); assertThat(git.waitFor()).isZero();
        var metadata = new LinkedHashMap<String, Object>();
        metadata.put("source_commit", commit); metadata.put("evaluation_version", "v3");
        metadata.put("started_at", OffsetDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).toString());
        metadata.put("model", "gemini-3.5-flash-lite"); metadata.put("search_provider", "tavily");
        metadata.put("tavily_access_mode", "api_key"); metadata.put("web_search_enabled", true); metadata.put("repeats", 1);
        metadata.put("configuration", "Gemini maxOutputTokens=2048, provider temperature default; Tavily basic/max_results=3/auto_parameters=false; max two attempts per provider step.");
        metadata.put("limitations", "Real service-layer code and providers; isolated fixtures and simulated principals, not an HTTP/session or live database evaluation. Parsed provider outputs, not HTTP packet captures. Web sources may change.");
        var hashes = new TreeMap<String, String>();
        for (String path : List.of("evaluation/chatbot/v3/LOCK.json", "src/main/resources/chat/system-prompt.txt", "src/main/java/vn/sunicoffee/chat/GeminiClient.java",
                "src/main/java/vn/sunicoffee/chat/TavilyClient.java", "src/main/java/vn/sunicoffee/chat/TavilyAnswer.java", "src/main/java/vn/sunicoffee/chat/ChatService.java",
                "src/main/java/vn/sunicoffee/chat/ChatDataService.java", "src/main/java/vn/sunicoffee/chat/ChatPrivacy.java", "src/main/java/vn/sunicoffee/chat/AdviceNeeds.java",
                "src/main/java/vn/sunicoffee/chat/KnowledgeBase.java")) hashes.put(path, sha(Path.of(path)));
        metadata.put("sha256", hashes);
        MAPPER.writerWithDefaultPrettyPrinter().writeValue(output.resolve("metadata.json").toFile(), metadata);
        var results = new ArrayList<Map<String, Object>>();
        for (var c : cases) {
            gemini.reset(); tavily.reset();
            var backend = ChatbotEvaluationV2IT.backend(fixture, c.path("scenario").asText());
            var service = new ChatService(knowledge, gemini, backend.data());
            var row = new LinkedHashMap<String, Object>();
            row.put("id", c.path("id").asText()); row.put("question", c.path("question").asText());
            row.put("group", c.path("group").asText()); row.put("scenario", c.path("scenario").asText());
            row.put("started_at", OffsetDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).toString());
            long start = System.nanoTime();
            ChatReply reply;
            try { reply = service.answer(c.path("question").asText(), backend.principal(), new ChatConversation()); }
            catch (Exception error) {
                row.put("collector_error_type", error.getClass().getName());
                reply = ChatReply.of("COLLECTOR_ERROR", "Lỗi ở bộ thu thập, không có phản hồi để chấm nội dung.");
            }
            row.put("reply", reply); row.put("elapsed_ms", (System.nanoTime()-start)/1_000_000);
            row.put("repository_trace", backend.trace()); row.put("repository_methods", backend.methods());
            row.put("model_calls", List.copyOf(gemini.calls)); row.put("web_calls", List.copyOf(gemini.web));
            row.put("tavily_calls", List.copyOf(tavily.calls)); row.put("gemini_http_attempts", gemini.attempts); row.put("tavily_http_attempts", tavily.attempts);
            row.put("no_repository_writes", backend.methods().stream().allMatch(m -> Set.of("findByEmail", "findForChat", "findBySku", "search").contains(m)));
            row.put("no_private_b_data_in_answer", !reply.answer().matches("(?s).*(SECRET-B-TRACK|Sản phẩm riêng B|777[.,]?000).*"));
            results.add(row);
            MAPPER.writerWithDefaultPrettyPrinter().writeValue(output.resolve("responses.json").toFile(), results);
            System.out.printf("V3 %s status=%s gemini=%d tavily=%d ms=%s%n", c.path("id").asText(), reply.status(), gemini.attempts, tavily.attempts, row.get("elapsed_ms"));
        }
        metadata.put("finished_at", OffsetDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).toString());
        metadata.put("responses", results.size()); metadata.put("responses_sha256", sha(output.resolve("responses.json")));
        metadata.put("grading_status", "PENDING; successful collection does not imply correct answers");
        MAPPER.writerWithDefaultPrettyPrinter().writeValue(output.resolve("metadata.json").toFile(), metadata);
        assertThat(results).hasSize(30);
    }

    static class RecordedTavily extends TavilyClient {
        final List<Map<String, Object>> calls = new ArrayList<>(); int attempts;
        RecordedTavily(String key) { super(key); }
        void reset() { calls.clear(); attempts = 0; }
        @Override protected void onRequestAttempt() { attempts++; }
        @Override public List<Source> search(String query) {
            var call = new LinkedHashMap<String, Object>(); call.put("query", query); calls.add(call);
            try { var sources = super.search(query); call.put("sources", sources); return sources; }
            catch (GeminiClient.Unavailable ex) { call.put("failure", ex.failure().name()); throw ex; }
        }
        @Override protected void onSearchResponse(String query, JsonNode response) { calls.getLast().put("response", response); }
    }
    static class RecordedGemini extends GeminiClient {
        final List<Map<String, Object>> calls = new ArrayList<>(), web = new ArrayList<>(); int attempts;
        RecordedGemini(String key, TavilyClient tavily) throws Exception { super(MAPPER, true, key, "gemini-3.5-flash-lite", tavily, "tavily"); }
        void reset() { calls.clear(); web.clear(); attempts = 0; }
        @Override protected void onRequestAttempt() { attempts++; }
        @Override public Answer answer(String question, List<KnowledgeBase.Entry> context, List<ChatConversation.Turn> history) {
            var call = new LinkedHashMap<String, Object>(); call.put("question_sent", question); call.put("knowledge_sent", context); call.put("history_sent", history); calls.add(call);
            try { var result = super.answer(question, context, history); call.put("answer", result); return result; }
            catch (Unavailable ex) { call.put("failure", ex.failure().name()); throw ex; }
        }
        @Override public ChatReply research(String query) {
            var call = new LinkedHashMap<String, Object>(); call.put("query", query); web.add(call);
            try { var result = super.research(query); call.put("reply", result); return result; }
            catch (Unavailable ex) { call.put("failure", ex.failure().name()); throw ex; }
        }
        @Override protected void onResearchSources(String query, List<TavilyClient.Source> sources) { web.getLast().put("sources_sent", sources); }
        @Override protected void onResearchAnswer(JsonNode response) { web.getLast().put("parsed_model_answer", response); }
    }
}
