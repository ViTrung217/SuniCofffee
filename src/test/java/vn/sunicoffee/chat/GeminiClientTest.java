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

class GeminiClientTest {
    final ObjectMapper mapper = new ObjectMapper();
    MockRestServiceServer server;
    GeminiClient client;
    final List<KnowledgeBase.Entry> context = List.of(new KnowledgeBase.Entry("SP02", "Dung tích", "80 ml", List.of("SRC01"), "Tham khảo"));
    @BeforeEach void setup() throws Exception {
        var builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new GeminiClient(mapper, true, "test-key-not-real", "gemini-3.1-flash-lite", builder) {
            @Override protected void pauseBeforeRetry(long millis) { }
        };
    }
    String response(String status, List<String> ids, String finish) throws Exception {
        String answer = mapper.writeValueAsString(Map.of("status", status, "answer", "Nội dung kiểm thử", "knowledgeIds", ids));
        return mapper.writeValueAsString(Map.of("candidates", List.of(Map.of("finishReason", finish,
            "content", Map.of("parts", List.of(Map.of("text", answer)))))));
    }
    @Test void usesHeaderAndStructuredOutputWithBoundedContext() throws Exception {
        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.1-flash-lite:generateContent"))
            .andExpect(method(HttpMethod.POST)).andExpect(header("x-goog-api-key", "test-key-not-real"))
            .andExpect(jsonPath("$.generationConfig.responseMimeType").value("application/json"))
            .andExpect(jsonPath("$.generationConfig.responseJsonSchema.required[0]").value("status"))
            .andExpect(jsonPath("$.generationConfig.maxOutputTokens").value(2048))
            .andExpect(jsonPath("$.contents[0].parts[0].text").value(org.hamcrest.Matchers.containsString("SP02")))
            .andRespond(withSuccess(response("ANSWER", List.of("SP02"), "STOP"), MediaType.APPLICATION_JSON));
        assertThat(client.answer("Bình chứa bao nhiêu?", context).knowledgeIds()).containsExactly("SP02");
        server.verify();
    }
    @Test void rejectsFabricatedCitation() throws Exception {
        server.expect(anything()).andRespond(withSuccess(response("ANSWER", List.of("NOT-A-SOURCE"), "STOP"), MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> client.answer("Câu hỏi", context)).isInstanceOf(GeminiClient.Unavailable.class);
        server.verify();
    }
    @Test void rejectsUncitedFactualAnswer() throws Exception {
        server.expect(anything()).andRespond(withSuccess(response("ANSWER", List.of(), "STOP"), MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> client.answer("Câu hỏi", context)).isInstanceOf(GeminiClient.Unavailable.class);
    }
    @Test void rejectsTruncatedAnswer() throws Exception {
        server.expect(anything()).andRespond(withSuccess(response("ANSWER", List.of("SP02"), "MAX_TOKENS"), MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> client.answer("Câu hỏi", context)).isInstanceOf(GeminiClient.Unavailable.class);
    }
    @Test void quotaFailureDoesNotRetryOrExposeRawError() {
        server.expect(anything()).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).body("test-key-not-real upstream detail"));
        assertThatThrownBy(() -> client.answer("Câu hỏi", context)).isInstanceOf(GeminiClient.Unavailable.class)
            .hasMessage("Gemini unavailable").hasNoCause();
        server.verify();
    }
    @Test void missingKeyMakesNoRequest() throws Exception {
        var disabled = new GeminiClient(mapper, true, "", "gemini-3.1-flash-lite", RestClient.builder());
        assertThat(disabled.ready()).isFalse();
        assertThatThrownBy(() -> disabled.answer("Câu hỏi", context)).isInstanceOf(GeminiClient.Unavailable.class);
        server.verify();
    }

    @Test void reportsSafeFailureCategories() {
        server.expect(anything()).andRespond(withStatus(HttpStatus.FORBIDDEN).body("secret upstream text"));
        assertThatThrownBy(() -> client.answer("Câu hỏi", context))
            .isInstanceOfSatisfying(GeminiClient.Unavailable.class, ex -> {
                assertThat(ex.failure()).isEqualTo(GeminiClient.Failure.KEY_REJECTED);
                assertThat(ex.getMessage()).doesNotContain("secret");
                assertThat(ex.getCause()).isNull();
            });
    }
    @Test void malformedResponseDoesNotLeakOrConsumeCapacityPermanently() throws Exception {
        for (int i=0; i<5; i++) server.expect(anything()).andRespond(withSuccess("not-json", MediaType.APPLICATION_JSON));
        server.expect(anything()).andRespond(withSuccess(response("ANSWER", List.of("SP02"), "STOP"), MediaType.APPLICATION_JSON));
        for (int i=0; i<5; i++) assertThatThrownBy(() -> client.answer("Câu hỏi", context))
            .isInstanceOfSatisfying(GeminiClient.Unavailable.class, ex -> assertThat(ex.failure()).isEqualTo(GeminiClient.Failure.INVALID_RESPONSE));
        assertThat(client.answer("Câu hỏi", context).status()).isEqualTo("ANSWER");
        server.verify();
    }
    @Test void refusalCanHaveNoCitations() throws Exception {
        server.expect(anything()).andRespond(withSuccess(response("OUT_OF_SCOPE", List.of(), "STOP"), MediaType.APPLICATION_JSON));
        assertThat(client.answer("Câu hỏi", context).status()).isEqualTo("OUT_OF_SCOPE");
    }
    @Test void serializesPreviousNeedsAlongsideCurrentQuestion() throws Exception {
        server.expect(anything()).andExpect(jsonPath("$.contents[0].parts[0].text").value(org.hamcrest.Matchers.allOf(
            org.hamcrest.Matchers.containsString("history"), org.hamcrest.Matchers.containsString("2 triệu"), org.hamcrest.Matchers.containsString("arabica"))))
            .andRespond(withSuccess(response("ANSWER", List.of("SP02"), "STOP"), MediaType.APPLICATION_JSON));
        client.answer("arabica", context, List.of(new ChatConversation.Turn("pha máy, 2 người, 2 triệu", "Tư vấn trước")));
        server.verify();
    }

    @Test void persistent503StopsAfterOneRetry() {
        server.expect(anything()).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        server.expect(anything()).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        assertThatThrownBy(() -> client.answer("Câu hỏi", context)).isInstanceOfSatisfying(GeminiClient.Unavailable.class,
            ex -> assertThat(ex.failure()).isEqualTo(GeminiClient.Failure.BUSY));
        server.verify();
    }

    @Test void quick503CanRecoverWithoutExposingProviderBody() throws Exception {
        server.expect(anything()).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE).body("private upstream detail"));
        server.expect(anything()).andRespond(withSuccess(response("ANSWER",List.of("SP02"),"STOP"),MediaType.APPLICATION_JSON));
        assertThat(client.answer("Câu hỏi",context).status()).isEqualTo("ANSWER");
        server.verify();
    }

    @Test void researchUsesSearchToolWithoutHistoryOrJsonSchema() throws Exception {
        org.springframework.test.util.ReflectionTestUtils.setField(client, "webSearchEnabled", true);
        server.expect(anything()).andExpect(jsonPath("$.tools[0].google_search").exists())
            .andExpect(jsonPath("$.generationConfig.responseMimeType").doesNotExist())
            .andExpect(jsonPath("$.contents[0].parts[0].text").value("{\"question\":\"Cà phê rang sáng là gì?\"}"))
            .andRespond(withSuccess(mapper.writeValueAsString(new GroundedAnswerTest().response("https://example.org/coffee", true, "STOP")), MediaType.APPLICATION_JSON));
        assertThat(client.research("Cà phê rang sáng là gì?").status()).isEqualTo("ANSWER");
        server.verify();
    }
    @Test void disabledSearchMakesNoNetworkRequest() {
        assertThat(client.research("Cà phê rang sáng là gì?").status()).isEqualTo("INSUFFICIENT");
        server.verify();
    }

    @Test void timeoutCanRecoverOnSecondAttempt() throws Exception {
        server.expect(anything()).andRespond(withException(new java.net.http.HttpTimeoutException("private provider detail")));
        server.expect(anything()).andRespond(withSuccess(response("ANSWER", List.of("SP02"), "STOP"), MediaType.APPLICATION_JSON));
        assertThat(client.answer("Câu hỏi", context).status()).isEqualTo("ANSWER");
        server.verify();
    }

    @Test void repeatedTimeoutIsClassifiedWithoutLeakingDetails() {
        for (int i=0; i<2; i++) server.expect(anything()).andRespond(withException(new java.net.http.HttpTimeoutException("private provider detail")));
        assertThatThrownBy(() -> client.answer("Câu hỏi", context)).isInstanceOfSatisfying(GeminiClient.Unavailable.class, ex -> {
            assertThat(ex.failure()).isEqualTo(GeminiClient.Failure.TIMEOUT);
            assertThat(ex.getMessage()).isEqualTo("Gemini unavailable");
            assertThat(ex.getCause()).isNull();
        });
        server.verify();
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(ints={500, 502, 503, 504})
    void transientHttpFailureRecoversOnce(int status) throws Exception {
        server.expect(anything()).andRespond(withStatus(HttpStatus.valueOf(status)));
        server.expect(anything()).andRespond(withSuccess(response("ANSWER", List.of("SP02"), "STOP"), MediaType.APPLICATION_JSON));
        assertThat(client.answer("Câu hỏi", context).status()).isEqualTo("ANSWER");
        server.verify();
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(ints={400, 401, 403, 404, 429})
    void permanentHttpFailureDoesNotRetry(int status) {
        server.expect(anything()).andRespond(withStatus(HttpStatus.valueOf(status)));
        assertThatThrownBy(() -> client.answer("Câu hỏi", context)).isInstanceOf(GeminiClient.Unavailable.class);
        server.verify();
    }

    @Test void connectionResetCanRecover() throws Exception {
        server.expect(anything()).andRespond(withException(new java.net.SocketException("Connection reset")));
        server.expect(anything()).andRespond(withSuccess(response("ANSWER", List.of("SP02"), "STOP"), MediaType.APPLICATION_JSON));
        assertThat(client.answer("Câu hỏi", context).status()).isEqualTo("ANSWER");
        server.verify();
    }

    @Test void certificateFailureDoesNotRetry() {
        server.expect(anything()).andRespond(withException(new javax.net.ssl.SSLHandshakeException("private cert data")));
        assertThatThrownBy(() -> client.answer("Câu hỏi", context)).isInstanceOfSatisfying(GeminiClient.Unavailable.class,
            ex -> assertThat(ex.failure()).isEqualTo(GeminiClient.Failure.NETWORK));
        server.verify();
    }

    @Test void respectsLongProviderCooldownWithoutImmediateRetry() {
        server.expect(anything()).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE).header("Retry-After", "60"));
        assertThatThrownBy(() -> client.answer("Câu hỏi", context)).isInstanceOf(GeminiClient.Unavailable.class);
        server.verify();
        assertThat(GeminiClient.retryDelayMillis("2")).isEqualTo(2000);
        assertThat(GeminiClient.retryDelayMillis("99999999999999999999")).isEqualTo(-1);
        assertThat(GeminiClient.retryDelayMillis("Mon, 30 Nov 2026 09:00:00 GMT")).isEqualTo(-1);
    }

    @Test void searchTimeoutUsesSameBoundedRecovery() throws Exception {
        org.springframework.test.util.ReflectionTestUtils.setField(client, "webSearchEnabled", true);
        server.expect(anything()).andRespond(withException(new java.net.SocketTimeoutException("Read timed out")));
        server.expect(anything()).andRespond(withSuccess(mapper.writeValueAsString(new GroundedAnswerTest().response("https://example.org/coffee", true, "STOP")), MediaType.APPLICATION_JSON));
        assertThat(client.research("Cà phê rang sáng là gì?").status()).isEqualTo("ANSWER");
        server.verify();
    }

    @Test void tavilyUsesRetrievedSnippetsWithoutGoogleSearchTool() throws Exception {
        var tavily = org.mockito.Mockito.mock(TavilyClient.class);
        org.mockito.Mockito.when(tavily.search("Cà phê honey là gì?")).thenReturn(List.of(
            new TavilyClient.Source("T1", "Source", "https://example.org/coffee", "Retrieved public snippet")));
        org.springframework.test.util.ReflectionTestUtils.setField(client, "tavily", tavily);
        org.springframework.test.util.ReflectionTestUtils.setField(client, "searchProvider", "tavily");
        org.springframework.test.util.ReflectionTestUtils.setField(client, "webSearchEnabled", true);
        String text = mapper.writeValueAsString(Map.of("status", "ANSWER", "statements", List.of(Map.of("text", "Có bằng chứng.", "sourceIds", List.of("T1")))));
        String raw = mapper.writeValueAsString(Map.of("candidates", List.of(Map.of("finishReason", "STOP", "content", Map.of("parts", List.of(Map.of("text", text)))))));
        server.expect(anything()).andExpect(jsonPath("$.tools").doesNotExist())
            .andExpect(jsonPath("$.contents[0].parts[0].text").value(org.hamcrest.Matchers.containsString("Retrieved public snippet")))
            .andRespond(withSuccess(raw, MediaType.APPLICATION_JSON));
        var reply = client.research("Cà phê honey là gì?");
        assertThat(reply.status()).isEqualTo("ANSWER"); assertThat(reply.sources()).hasSize(1); server.verify();
    }

    @Test void noTavilyResultsSkipsGeminiSynthesis() {
        var tavily = org.mockito.Mockito.mock(TavilyClient.class);
        org.mockito.Mockito.when(tavily.search(org.mockito.ArgumentMatchers.anyString())).thenReturn(List.of());
        org.springframework.test.util.ReflectionTestUtils.setField(client, "tavily", tavily);
        org.springframework.test.util.ReflectionTestUtils.setField(client, "searchProvider", "tavily");
        org.springframework.test.util.ReflectionTestUtils.setField(client, "webSearchEnabled", true);
        assertThat(client.research("Cà phê honey là gì?").status()).isEqualTo("INSUFFICIENT"); server.verify();
    }

}
