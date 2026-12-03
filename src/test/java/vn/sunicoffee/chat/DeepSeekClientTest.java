package vn.sunicoffee.chat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.*;
import org.springframework.http.*;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class DeepSeekClientTest {
    final ObjectMapper mapper = new ObjectMapper();
    MockRestServiceServer server;
    DeepSeekClient client;
    final List<KnowledgeBase.Entry> context = List.of(new KnowledgeBase.Entry("SP02", "Dung tích", "80 ml", List.of("SRC01"), "Tham khảo"));
    @BeforeEach void setup() throws Exception {
        var builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new DeepSeekClient(mapper, true, "test-key-not-real", builder) {
            @Override protected void pauseBeforeRetry(long millis) { }
        };
    }
    String response(String status, List<String> ids, String finish) throws Exception {
        String answer = mapper.writeValueAsString(Map.of("status", status, "answer", "Nội dung kiểm thử", "knowledgeIds", ids));
        return mapper.writeValueAsString(Map.of("choices", List.of(Map.of("finish_reason", finish,
            "message", Map.of("role", "assistant", "content", answer)))));
    }
    @Test void usesHeaderAndStructuredOutputWithBoundedContext() throws Exception {
        server.expect(requestTo("https://vsllm.cc/v1/chat/completions"))
            .andExpect(method(HttpMethod.POST)).andExpect(header("Authorization", "Bearer test-key-not-real"))
            .andExpect(jsonPath("$.model").value("deepseek-v4.1-flash-官方"))
            .andExpect(jsonPath("$.stream").value(false))
            .andExpect(jsonPath("$.tools").doesNotExist())
            .andExpect(jsonPath("$.messages[0].role").value("system"))
            .andExpect(jsonPath("$.messages[1].role").value("user"))
            .andExpect(jsonPath("$.max_tokens").value(2048))
            .andExpect(jsonPath("$.messages[1].content").value(org.hamcrest.Matchers.containsString("SP02")))
            .andRespond(withSuccess(response("ANSWER", List.of("SP02"), "stop"), MediaType.APPLICATION_JSON));
        assertThat(client.answer("Bình chứa bao nhiêu?", context).knowledgeIds()).containsExactly("SP02");
        server.verify();
    }
    @Test void rejectsFabricatedCitation() throws Exception {
        server.expect(anything()).andRespond(withSuccess(response("ANSWER", List.of("NOT-A-SOURCE"), "stop"), MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> client.answer("Câu hỏi", context)).isInstanceOf(DeepSeekClient.Unavailable.class);
        server.verify();
    }
    @Test void allowsUncitedGeneralCoffeeKnowledge() throws Exception {
        server.expect(anything()).andRespond(withSuccess(response("ANSWER", List.of(), "stop"), MediaType.APPLICATION_JSON));
        assertThat(client.answer("Vì sao cà phê có vị chua?", context).knowledgeIds()).isEmpty();
        server.verify();
    }
    @Test void rejectsTruncatedAnswer() throws Exception {
        server.expect(anything()).andRespond(withSuccess(response("ANSWER", List.of("SP02"), "length"), MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> client.answer("Câu hỏi", context)).isInstanceOf(DeepSeekClient.Unavailable.class);
    }
    @Test void quotaFailureDoesNotRetryOrExposeRawError() {
        server.expect(anything()).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).body("test-key-not-real upstream detail"));
        assertThatThrownBy(() -> client.answer("Câu hỏi", context)).isInstanceOf(DeepSeekClient.Unavailable.class)
            .hasMessage("VSLLM unavailable").hasNoCause();
        server.verify();
    }
    @Test void missingKeyMakesNoRequest() throws Exception {
        var disabled = new DeepSeekClient(mapper, true, "", RestClient.builder());
        assertThat(disabled.ready()).isFalse();
        assertThatThrownBy(() -> disabled.answer("Câu hỏi", context)).isInstanceOf(DeepSeekClient.Unavailable.class);
        server.verify();
    }

    @Test void reportsSafeFailureCategories() {
        server.expect(anything()).andRespond(withStatus(HttpStatus.FORBIDDEN).body("secret upstream text"));
        assertThatThrownBy(() -> client.answer("Câu hỏi", context))
            .isInstanceOfSatisfying(DeepSeekClient.Unavailable.class, ex -> {
                assertThat(ex.failure()).isEqualTo(DeepSeekClient.Failure.KEY_REJECTED);
                assertThat(ex.getMessage()).doesNotContain("secret");
                assertThat(ex.getCause()).isNull();
            });
    }
    @Test void malformedResponseDoesNotLeakOrConsumeCapacityPermanently() throws Exception {
        for (int i=0; i<5; i++) server.expect(anything()).andRespond(withSuccess("not-json", MediaType.APPLICATION_JSON));
        server.expect(anything()).andRespond(withSuccess(response("ANSWER", List.of("SP02"), "stop"), MediaType.APPLICATION_JSON));
        for (int i=0; i<5; i++) assertThatThrownBy(() -> client.answer("Câu hỏi", context))
            .isInstanceOfSatisfying(DeepSeekClient.Unavailable.class, ex -> assertThat(ex.failure()).isEqualTo(DeepSeekClient.Failure.INVALID_RESPONSE));
        assertThat(client.answer("Câu hỏi", context).status()).isEqualTo("ANSWER");
        server.verify();
    }
    @Test void refusalCanHaveNoCitations() throws Exception {
        server.expect(anything()).andRespond(withSuccess(response("OUT_OF_SCOPE", List.of(), "stop"), MediaType.APPLICATION_JSON));
        assertThat(client.answer("Câu hỏi", context).status()).isEqualTo("OUT_OF_SCOPE");
    }
    @Test void serializesPreviousNeedsAlongsideCurrentQuestion() throws Exception {
        server.expect(anything()).andExpect(jsonPath("$.messages[1].content").value(org.hamcrest.Matchers.allOf(
            org.hamcrest.Matchers.containsString("history"), org.hamcrest.Matchers.containsString("2 triệu"), org.hamcrest.Matchers.containsString("arabica"))))
            .andRespond(withSuccess(response("ANSWER", List.of("SP02"), "stop"), MediaType.APPLICATION_JSON));
        client.answer("arabica", context, List.of(new ChatConversation.Turn("pha máy, 2 người, 2 triệu", "Tư vấn trước")));
        server.verify();
    }

    @Test void persistent503StopsAfterOneRetry() {
        server.expect(anything()).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        server.expect(anything()).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        assertThatThrownBy(() -> client.answer("Câu hỏi", context)).isInstanceOfSatisfying(DeepSeekClient.Unavailable.class,
            ex -> assertThat(ex.failure()).isEqualTo(DeepSeekClient.Failure.BUSY));
        server.verify();
    }

    @Test void quick503CanRecoverWithoutExposingProviderBody() throws Exception {
        server.expect(anything()).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE).body("private upstream detail"));
        server.expect(anything()).andRespond(withSuccess(response("ANSWER",List.of("SP02"),"stop"),MediaType.APPLICATION_JSON));
        assertThat(client.answer("Câu hỏi",context).status()).isEqualTo("ANSWER");
        server.verify();
    }



    @Test void timeoutCanRecoverOnSecondAttempt() throws Exception {
        server.expect(anything()).andRespond(withException(new java.net.http.HttpTimeoutException("private provider detail")));
        server.expect(anything()).andRespond(withSuccess(response("ANSWER", List.of("SP02"), "stop"), MediaType.APPLICATION_JSON));
        assertThat(client.answer("Câu hỏi", context).status()).isEqualTo("ANSWER");
        server.verify();
    }

    @Test void repeatedTimeoutIsClassifiedWithoutLeakingDetails() {
        for (int i=0; i<2; i++) server.expect(anything()).andRespond(withException(new java.net.http.HttpTimeoutException("private provider detail")));
        assertThatThrownBy(() -> client.answer("Câu hỏi", context)).isInstanceOfSatisfying(DeepSeekClient.Unavailable.class, ex -> {
            assertThat(ex.failure()).isEqualTo(DeepSeekClient.Failure.TIMEOUT);
            assertThat(ex.getMessage()).isEqualTo("VSLLM unavailable");
            assertThat(ex.getCause()).isNull();
        });
        server.verify();
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(ints={500, 502, 503, 504})
    void transientHttpFailureRecoversOnce(int status) throws Exception {
        server.expect(anything()).andRespond(withStatus(HttpStatus.valueOf(status)));
        server.expect(anything()).andRespond(withSuccess(response("ANSWER", List.of("SP02"), "stop"), MediaType.APPLICATION_JSON));
        assertThat(client.answer("Câu hỏi", context).status()).isEqualTo("ANSWER");
        server.verify();
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(ints={400, 401, 403, 404, 429})
    void permanentHttpFailureDoesNotRetry(int status) {
        server.expect(anything()).andRespond(withStatus(HttpStatus.valueOf(status)));
        assertThatThrownBy(() -> client.answer("Câu hỏi", context)).isInstanceOf(DeepSeekClient.Unavailable.class);
        server.verify();
    }

    @Test void connectionResetCanRecover() throws Exception {
        server.expect(anything()).andRespond(withException(new java.net.SocketException("Connection reset")));
        server.expect(anything()).andRespond(withSuccess(response("ANSWER", List.of("SP02"), "stop"), MediaType.APPLICATION_JSON));
        assertThat(client.answer("Câu hỏi", context).status()).isEqualTo("ANSWER");
        server.verify();
    }

    @Test void certificateFailureDoesNotRetry() {
        server.expect(anything()).andRespond(withException(new javax.net.ssl.SSLHandshakeException("private cert data")));
        assertThatThrownBy(() -> client.answer("Câu hỏi", context)).isInstanceOfSatisfying(DeepSeekClient.Unavailable.class,
            ex -> assertThat(ex.failure()).isEqualTo(DeepSeekClient.Failure.NETWORK));
        server.verify();
    }

    @Test void respectsLongProviderCooldownWithoutImmediateRetry() {
        server.expect(anything()).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE).header("Retry-After", "60"));
        assertThatThrownBy(() -> client.answer("Câu hỏi", context)).isInstanceOf(DeepSeekClient.Unavailable.class);
        server.verify();
        assertThat(DeepSeekClient.retryDelayMillis("2")).isEqualTo(2000);
        assertThat(DeepSeekClient.retryDelayMillis("99999999999999999999")).isEqualTo(-1);
        assertThat(DeepSeekClient.retryDelayMillis("Mon, 30 Nov 2026 09:00:00 GMT")).isEqualTo(-1);
    }




    @Test void slowTimeoutDoesNotStartAnotherFullAttempt() throws Exception {
        var builder = RestClient.builder();
        var boundedServer = MockRestServiceServer.bindTo(builder).build();
        var bounded = new DeepSeekClient(mapper, true, "test-key-not-real", builder) {
            int ticks;
            @Override protected long nanoTime() { return ticks++ == 0 ? 0 : 18_000_000_000L; }
            @Override protected void pauseBeforeRetry(long millis) { throw new AssertionError("Retry exceeds total budget"); }
        };
        boundedServer.expect(anything()).andRespond(withException(new java.net.http.HttpTimeoutException("test")));
        assertThatThrownBy(() -> bounded.answer("Câu hỏi", context)).isInstanceOfSatisfying(DeepSeekClient.Unavailable.class,
            e -> assertThat(e.failure()).isEqualTo(DeepSeekClient.Failure.TIMEOUT));
        boundedServer.verify();
    }
}
