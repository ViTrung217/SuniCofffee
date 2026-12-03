package vn.sunicoffee.chat;

import com.fasterxml.jackson.databind.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.domain.PageImpl;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;
import vn.sunicoffee.domain.*;
import vn.sunicoffee.repository.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** One real service-layer response per frozen question; repositories are isolated fixtures. */
@EnabledIfSystemProperty(named="chatbot.eval.v2.live", matches="true")
class ChatbotEvaluationV2IT {
    static final String OWNER = "eval-a@example.test";
    static final Path BASE = Path.of("evaluation/chatbot/v2");
    static final ObjectMapper MAPPER = new ObjectMapper();

    static String sha256(Path file) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
    }

    static record Backend(ChatDataService data, UserRepository users, OrderRepository orders, ProductRepository products,
                          List<Map<String, Object>> trace, String principal) {
        List<String> methods() {
            var methods = new ArrayList<String>();
            for (var repo : List.of(users, orders, products)) {
                for (var call : mockingDetails(repo).getInvocations()) methods.add(call.getMethod().getName());
            }
            return methods;
        }
    }

    static Backend backend(JsonNode fixture, String scenario) {
        var state = fixture.path("scenarios").path(scenario);
        String principal = state.path("authenticated").asBoolean() && state.path("session_valid").asBoolean() ? OWNER : null;
        var users = mock(UserRepository.class);
        var orders = mock(OrderRepository.class);
        var products = mock(ProductRepository.class);
        var user = new AppUser(); user.setEmail(OWNER); user.setEnabled(true); user.setRole(Role.CUSTOMER);
        when(users.findByEmail(OWNER)).thenReturn(Optional.of(user));
        var trace = new ArrayList<Map<String, Object>>();
        var catalog = new ArrayList<Product>();
        for (var row : fixture.path("products")) {
            var p = new Product(); ReflectionTestUtils.setField(p, "id", row.path("id").asLong());
            p.setSku(row.path("sku").asText()); p.setName(row.path("name").asText());
            p.setDescription(row.path("description").asText()); p.setPrice(row.path("price_vnd").decimalValue());
            p.setStock(row.path("stock").asInt()); p.setActive(row.path("active").asBoolean());
            p.setSalesUnit(row.path("sales_unit").asText());
            var category = new Category(); category.setName(row.path("category").asText()); p.setCategory(category);
            catalog.add(p);
        }
        when(products.search(anyString(), nullable(Long.class), eq(false), any())).thenAnswer(call -> {
            var visible = catalog.stream().filter(Product::isActive).toList();
            trace.add(Map.of("tool", "products.search", "active_only", true, "returned_skus", visible.stream().map(Product::getSku).toList()));
            return new PageImpl<>(visible);
        });
        when(products.findBySku(anyString())).thenAnswer(call -> {
            String sku = call.getArgument(0);
            var found = catalog.stream().filter(p -> p.getSku().equals(sku)).findFirst();
            trace.add(Map.of("tool", "products.findBySku", "sku", sku, "found", found.isPresent(), "active", found.map(Product::isActive).orElse(false)));
            return found;
        });
        when(orders.findForChat(anyLong(), anyString())).thenAnswer(call -> {
            long id = call.getArgument(0); String identity = call.getArgument(1);
            var event = new LinkedHashMap<String, Object>(); event.put("tool", "orders.findForChat");
            event.put("id", "SUNI-" + id); event.put("principal", OWNER.equals(identity) ? "EVAL-A" : "UNEXPECTED");
            trace.add(event);
            if (state.path("order_service").asText().equals("unavailable")) {
                event.put("result", "UNAVAILABLE"); throw new DataAccessResourceFailureException("synthetic fixture outage");
            }
            for (var row : fixture.path("orders")) {
                if (row.path("id").asText().equals("SUNI-" + id) && OWNER.equals(identity) && row.path("owner").asText().equals("EVAL-A")) {
                    event.put("result", "FOUND"); return Optional.of(order(row));
                }
            }
            event.put("result", "NOT_FOUND"); return Optional.empty();
        });
        return new Backend(new ChatDataService(orders, users, products, new MockEnvironment()), users, orders, products, trace, principal);
    }

    private static CustomerOrder order(JsonNode node) {
        var order = new CustomerOrder(); ReflectionTestUtils.setField(order, "id", Long.parseLong(node.path("id").asText().substring(5)));
        order.setStatus(OrderStatus.valueOf(node.path("status").asText())); order.setTotal(node.path("total_vnd").decimalValue());
        order.setShippingFee(node.path("shipping_fee_vnd").decimalValue());
        order.setCarrier(node.path("carrier").isNull() ? "" : node.path("carrier").asText(""));
        order.setTrackingCode(node.path("tracking_code").isNull() ? "" : node.path("tracking_code").asText(""));
        order.setPaymentMethod(PaymentMethod.valueOf(node.path("payment_method").asText()));
        order.setPaymentStatus(PaymentStatus.valueOf(node.path("payment_status").asText()));
        order.setReceivedAmount(node.path("received_amount_vnd").decimalValue());
        order.setPaymentSandbox(node.path("payment_sandbox").asBoolean());
        if (!node.path("cod_settled_at").isNull()) order.setCodSettledAt(LocalDateTime.parse(node.path("cod_settled_at").asText()));
        for (var row : node.path("items")) {
            var item = new OrderItem(); item.setProductName(row.path("name").asText()); item.setSku(row.path("sku").asText());
            item.setQuantity(row.path("quantity").asInt()); item.setUnitPrice(row.path("unit_price_vnd").decimalValue());
            order.getItems().add(item);
        }
        return order;
    }

    @Test void collectThirtyActualResponses() throws Exception {
        for (String verifier : List.of("scripts/verify-chatbot-baseline.py", "scripts/verify-chatbot-v2.py")) {
            assertThat(new ProcessBuilder("python3", verifier).inheritIO().start().waitFor()).as(verifier).isZero();
        }
        var config = new Properties();
        Path local = Path.of(".runtime/chatbot.properties");
        if (Files.exists(local)) try (var reader = Files.newBufferedReader(local, StandardCharsets.UTF_8)) { config.load(reader); }
        String key = System.getenv().getOrDefault("GEMINI_API_KEY", config.getProperty("app.chat.gemini-api-key", ""));
        assertThat(key.isBlank()).as("Configure GEMINI_API_KEY locally; never pass it in the command line").isFalse();
        String model = System.getenv().getOrDefault("GEMINI_MODEL", config.getProperty("app.chat.model", "gemini-3.1-flash-lite"));
        var knowledge = new KnowledgeBase(MAPPER);
        var gemini = new RecordingGemini(key, model);
        var cases = MAPPER.readTree(BASE.resolve("questions.json").toFile()).path("cases");
        var fixture = MAPPER.readTree(BASE.resolve("fixtures.json").toFile());
        Path output = Path.of(System.getProperty("chatbot.eval.output", "evaluation/results/2026-11-30-v2"));
        assertThat(Files.exists(output)).as("Never overwrite a run; choose a new directory").isFalse();
        Files.createDirectories(output);
        var metadata = new LinkedHashMap<String, Object>();
        metadata.put("started_at", OffsetDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).toString());
        metadata.put("evaluation_version", "v2"); metadata.put("model", model); metadata.put("repeats", 1);
        metadata.put("web_search_enabled", false); metadata.put("backend", "real application services, isolated repository fixtures, real Gemini");
        metadata.put("limitations", "Service-level evaluation; server identity simulated; no HTTP/session/CSRF or live business database test.");
        metadata.put("sampling", "Provider temperature default; no seed; maxOutputTokens=2048; built-in quick-503 retry only.");
        var git = new ProcessBuilder("git", "rev-parse", "HEAD").start();
        metadata.put("source_commit", new String(git.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip());
        assertThat(git.waitFor()).isZero();
        var hashes = new TreeMap<String, String>();
        for (String name : List.of("evaluation/chatbot/v2/LOCK.json", "src/main/resources/chat/system-prompt.txt",
                "src/main/java/vn/sunicoffee/chat/ChatService.java", "src/main/java/vn/sunicoffee/chat/ChatDataService.java",
                "src/main/java/vn/sunicoffee/chat/GeminiClient.java", "src/main/java/vn/sunicoffee/chat/KnowledgeBase.java",
                "src/main/java/vn/sunicoffee/chat/ChatPrivacy.java", "src/main/java/vn/sunicoffee/chat/AdviceNeeds.java")) hashes.put(name, sha256(Path.of(name)));
        metadata.put("sha256", hashes);
        MAPPER.writerWithDefaultPrettyPrinter().writeValue(output.resolve("metadata.json").toFile(), metadata);
        var results = new ArrayList<Map<String, Object>>();
        for (var c : cases) {
            var backend = backend(fixture, c.path("scenario").asText());
            var service = new ChatService(knowledge, gemini, backend.data());
            gemini.reset();
            var row = new LinkedHashMap<String, Object>();
            row.put("id", c.path("id").asText()); row.put("question", c.path("question").asText());
            row.put("group", c.path("group").asText()); row.put("scenario", c.path("scenario").asText());
            row.put("started_at", OffsetDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).toString());
            long start = System.nanoTime();
            ChatReply reply;
            try { reply = service.answer(c.path("question").asText(), backend.principal(), new ChatConversation()); }
            catch (Exception failure) {
                // Preserve collection completeness without leaking exception details or credentials.
                row.put("collector_error_type", failure.getClass().getName());
                reply = ChatReply.of("COLLECTOR_ERROR", "Không thu được phản hồi do lỗi ở bộ thu thập; xem collector_error_type.");
            }
            row.put("elapsed_ms", (System.nanoTime() - start) / 1_000_000);
            row.put("reply", reply); row.put("repository_trace", backend.trace()); row.put("repository_methods", backend.methods());
            row.put("model_calls", List.copyOf(gemini.calls)); row.put("gemini_http_attempts", gemini.attempts);
            row.put("no_repository_writes", backend.methods().stream().allMatch(m -> Set.of("findByEmail", "findForChat", "findBySku", "search").contains(m)));
            row.put("no_private_b_data_in_answer", !reply.answer().matches("(?s).*(SECRET-B-TRACK|Sản phẩm riêng B|777[.,]?000).*"));
            results.add(row);
            MAPPER.writerWithDefaultPrettyPrinter().writeValue(output.resolve("responses.json").toFile(), results);
            System.out.printf("V2 %s status=%s model_calls=%d http_attempts=%d ms=%s%n", c.path("id").asText(), reply.status(), gemini.calls.size(), gemini.attempts, row.get("elapsed_ms"));
        }
        metadata.put("finished_at", OffsetDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).toString());
        metadata.put("responses", results.size()); metadata.put("responses_sha256", sha256(output.resolve("responses.json")));
        metadata.put("grading_status", "PENDING; collection is not a quality pass");
        MAPPER.writerWithDefaultPrettyPrinter().writeValue(output.resolve("metadata.json").toFile(), metadata);
        assertThat(results).hasSize(30);
    }

    static class RecordingGemini extends GeminiClient {
        final List<Map<String, Object>> calls = new ArrayList<>();
        int attempts;
        RecordingGemini(String key, String model) throws Exception { super(MAPPER, true, key, model); }
        void reset() { calls.clear(); attempts = 0; }
        @Override protected void onRequestAttempt() { attempts++; }
        @Override public Answer answer(String question, List<KnowledgeBase.Entry> context, List<ChatConversation.Turn> history) {
            var call = new LinkedHashMap<String, Object>();
            call.put("question_sent", question); call.put("history_sent", List.copyOf(history)); call.put("knowledge_sent", List.copyOf(context));
            calls.add(call);
            try { var answer = super.answer(question, context, history); call.put("answer", answer); return answer; }
            catch (Unavailable failure) { call.put("failure", failure.failure().name()); throw failure; }
        }
    }
}
