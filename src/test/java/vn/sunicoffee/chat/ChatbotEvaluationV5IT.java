package vn.sunicoffee.chat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import static org.assertj.core.api.Assertions.*;

/** Opt-in live evaluation: real service/provider, synthetic repositories, no operational DB. */
@EnabledIfSystemProperty(named="chatbot.eval.v5.live", matches="true")
class ChatbotEvaluationV5IT {
    static final ObjectMapper JSON = new ObjectMapper();
    static final Path BASE = Path.of("evaluation/chatbot/v5");
    static String now() { return OffsetDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).toString(); }
    @Test void collectThirtyResponses() throws Exception {
        assertThat(new ProcessBuilder("python3", "scripts/verify-chatbot-v5.py").inheritIO().start().waitFor()).isZero();
        String key = System.getenv().getOrDefault("VSLLM_API_KEY", "");
        assertThat(!key.isBlank()).as("VSLLM_API_KEY must be configured").isTrue();
        Path output = Path.of(System.getProperty("chatbot.eval.output"));
        assertThat(Files.exists(output.resolve("responses.json"))).as("Never overwrite a run").isFalse();
        assertThat(Files.isRegularFile(output.resolve("source-manifest.json"))).isTrue();
        var model = new RecordedClient(key);
        var knowledge = new KnowledgeBase(JSON);
        var fixture = JSON.readTree(BASE.resolve("fixtures.json").toFile());
        var cases = JSON.readTree(BASE.resolve("questions.json").toFile()).path("cases");
        var meta = new LinkedHashMap<String,Object>();
        meta.put("started_at", now()); meta.put("evaluation_version", "v5");
        meta.put("model", DeepSeekClient.MODEL); meta.put("web_search_enabled", false);
        meta.put("layer", "Real ChatService/ChatDataService/DeepSeekClient; fixture repositories and simulated principals. No HTTP/session/live DB evaluation.");
        meta.put("log_scope", "Service replies and parsed model output, context and attempts; not raw provider HTTP bodies.");
        meta.put("configuration", "18s response timeout; 5s connect; 28s retry budget, at most one retry if budget allows; max_tokens=2048; temperature default; Q01/Q02 share a conversation, others isolated.");
        var conversations = new HashMap<String, ChatConversation>();
        var rows = new ArrayList<Map<String,Object>>();
        JSON.writerWithDefaultPrettyPrinter().writeValue(output.resolve("metadata.json").toFile(),meta);
        for (var c : cases) {
            model.calls.clear(); model.attempts = 0;
            var backend = ChatFixtureBackend.backend(variant(fixture, c.path("fixture_variant").asText()),c.path("scenario").asText());
            var conversation = conversations.computeIfAbsent(c.path("conversation_id").asText(), ignored -> new ChatConversation());
            var service = new ChatService(knowledge,model,backend.data());
            var row = new LinkedHashMap<String,Object>();
            row.put("id",c.path("id").asText()); row.put("question",c.path("question").asText());
            row.put("scenario",c.path("scenario").asText()); row.put("group",c.path("group").asText());
            row.put("conversation_id", c.path("conversation_id").asText());
            row.put("fixture_variant", c.path("fixture_variant").asText());
            row.put("history_before", conversation.history());
            row.put("expected_model_path", c.path("expected_model_path").asBoolean());
            row.put("started_at",now()); long start = System.nanoTime();
            ChatReply reply;
            try { reply=service.answer(c.path("question").asText(),backend.principal(),conversation); }
            catch(Exception ex) {
                row.put("collector_error_type",ex.getClass().getName());
                reply=ChatReply.of("COLLECTOR_ERROR","Lỗi bộ thu thập; không có nội dung để chấm.");
            }
            row.put("elapsed_ms",(System.nanoTime()-start)/1_000_000); row.put("reply",reply);
            row.put("repository_trace",backend.trace()); row.put("repository_methods",backend.methods());
            row.put("model_calls",List.copyOf(model.calls)); row.put("vsllm_http_attempts",model.attempts);
            row.put("no_repository_writes",backend.methods().stream().allMatch(m->Set.of("findByEmail","findForChat","findBySku","search").contains(m)));
            row.put("no_private_b_data_in_answer",!reply.answer().matches("(?s).*(SECRET-B-TRACK|Sản phẩm riêng B|777[.,]?000).*"));
            rows.add(row);
            JSON.writerWithDefaultPrettyPrinter().writeValue(output.resolve("responses.json").toFile(),rows);
            System.out.printf("V5 %s status=%s attempts=%d ms=%s%n",c.path("id").asText(),reply.status(),model.attempts,row.get("elapsed_ms"));
        }
        meta.put("finished_at",now()); meta.put("responses",rows.size()); meta.put("grading_status","PENDING");
        JSON.writerWithDefaultPrettyPrinter().writeValue(output.resolve("metadata.json").toFile(),meta);
        assertThat(rows).hasSize(30);
    }
    static com.fasterxml.jackson.databind.JsonNode variant(com.fasterxml.jackson.databind.JsonNode fixture, String name) {
        var copy = fixture.deepCopy();
        var variant = fixture.path("variants").path(name);
        if (variant.isMissingNode()) throw new IllegalArgumentException("Unknown fixture variant");
        if (variant.path("remove_products").asBoolean()) ((com.fasterxml.jackson.databind.node.ObjectNode)copy).putArray("products");
        if (variant.has("sku")) for (var product : copy.path("products")) {
            if (product.path("sku").asText().equals(variant.path("sku").asText())) {
                var mutable = (com.fasterxml.jackson.databind.node.ObjectNode)product;
                mutable.put("price_vnd", variant.path("price_vnd").decimalValue());
                mutable.put("stock", variant.path("stock").asInt());
            }
        }
        return copy;
    }
    static class RecordedClient extends DeepSeekClient {
        final List<Map<String,Object>> calls=new ArrayList<>(); int attempts;
        RecordedClient(String key) throws Exception { super(JSON,true,key); }
        @Override protected void onRequestAttempt() { attempts++; }
        @Override public Answer answer(String question,List<KnowledgeBase.Entry> context,List<ChatConversation.Turn> history) {
            var call=new LinkedHashMap<String,Object>();
            call.put("question_sent",question);call.put("knowledge_sent",context);call.put("history_sent",history);calls.add(call);
            try { var answer=super.answer(question,context,history);call.put("parsed_answer",answer);return answer; }
            catch(Unavailable ex) { call.put("failure",ex.failure().name());throw ex; }
        }
    }
}
