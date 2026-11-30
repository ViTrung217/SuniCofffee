package vn.sunicoffee.chat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.test.util.ReflectionTestUtils;
import static org.assertj.core.api.Assertions.*;

/** Opt-in live connectivity probe, separate from frozen evaluation results. */
@EnabledIfSystemProperty(named="chatbot.connectivity.live", matches="true")
class ChatbotConnectivityIT {
    @Test void collectKnowledgeAndPublicSearchResponses() throws Exception {
        var mapper = new ObjectMapper();
        var properties = new Properties();
        try (var reader = Files.newBufferedReader(Path.of(".runtime/chatbot.properties"))) { properties.load(reader); }
        String key = System.getenv().getOrDefault("GEMINI_API_KEY", properties.getProperty("app.chat.gemini-api-key", ""));
        String model = System.getenv().getOrDefault("GEMINI_MODEL", properties.getProperty("app.chat.model", "gemini-3.1-flash-lite"));
        assertThat(key.isBlank()).as("Gemini key must be configured locally").isFalse();
        var attempts = new int[]{0};
        var gemini = new GeminiClient(mapper, true, key, model) {
            @Override protected void onRequestAttempt() { attempts[0]++; }
        };
        ReflectionTestUtils.setField(gemini, "webSearchEnabled", true);
        var knowledge = new KnowledgeBase(mapper);
        var fixture = mapper.readTree(Path.of("evaluation/chatbot/v2/fixtures.json").toFile());
        Path output = Path.of(System.getProperty("chatbot.connectivity.output", ".runtime/chatbot-connectivity.json"));
        assertThat(Files.exists(output)).as("Preserve earlier probe results").isFalse();
        Files.createDirectories(output.toAbsolutePath().getParent());
        var results = new ArrayList<Map<String, Object>>();
        var report = new LinkedHashMap<String, Object>();
        report.put("started_at", OffsetDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).toString());
        report.put("model", model); report.put("web_search_enabled", true);
        report.put("scope", "Connectivity smoke test; real services/Gemini/Search, isolated fixtures. Not a regrade of v2.");
        report.put("responses", results);
        for (String question : List.of(
                "Bình nước và giỏ tiêu chuẩn Picopresso có thông số gì?",
                "V60 nhựa 02 pha được mấy cốc và có kích thước bao nhiêu?",
                "Theo Blue Bottle, pha French press dùng bao nhiêu cà phê và nước, xay thế nào, chờ bao lâu rồi ép?",
                "Cà phê chế biến honey khác washed thế nào?",
                "Vì sao thành phần khoáng trong nước pha ảnh hưởng hương vị cà phê?",
                "Có thể bảo quản hạt cà phê trong ngăn đá không?")) {
            attempts[0] = 0;
            var backend = ChatbotEvaluationV2IT.backend(fixture, "public");
            var service = new ChatService(knowledge, gemini, backend.data());
            long start = System.nanoTime();
            var reply = service.answer(question, null, new ChatConversation());
            var row = new LinkedHashMap<String, Object>();
            row.put("question", question); row.put("reply", reply);
            row.put("elapsed_ms", (System.nanoTime()-start)/1_000_000); row.put("http_attempts", attempts[0]);
            results.add(row);
            mapper.writerWithDefaultPrettyPrinter().writeValue(output.toFile(), report);
            System.out.printf("Connectivity %d status=%s attempts=%d ms=%s%n", results.size(), reply.status(), attempts[0], row.get("elapsed_ms"));
        }
        report.put("finished_at", OffsetDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).toString());
        mapper.writerWithDefaultPrettyPrinter().writeValue(output.toFile(), report);
        assertThat(results).hasSize(6);
    }
}
