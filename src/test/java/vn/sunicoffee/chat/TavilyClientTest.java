package vn.sunicoffee.chat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.http.*;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class TavilyClientTest {
    final ObjectMapper mapper = new ObjectMapper();
    MockRestServiceServer server;
    TavilyClient client;
    @BeforeEach void setup() {
        var builder = RestClient.builder(); server = MockRestServiceServer.bindTo(builder).build();
        client = new TavilyClient("test-tavily-key", builder) { @Override protected void pauseBeforeRetry(long millis) {} };
    }
    String results() throws Exception {
        return mapper.writeValueAsString(Map.of("results", List.of(
            Map.of("url", "https://example.org/coffee", "title", "Coffee", "content", "Public evidence"),
            Map.of("url", "https://example.org/coffee", "title", "Duplicate", "content", "Duplicate"),
            Map.of("url", "http://localhost/secret", "title", "Unsafe", "content", "Not allowed"))));
    }
    @Test void sendsOnlyPublicQueryAndBoundsCostAndSources() throws Exception {
        server.expect(requestTo("https://api.tavily.com/search")).andExpect(header("Authorization", "Bearer test-tavily-key"))
            .andExpect(jsonPath("$.query").value("Cà phê honey khác washed thế nào?"))
            .andExpect(jsonPath("$.search_depth").value("basic")).andExpect(jsonPath("$.max_results").value(3))
            .andExpect(jsonPath("$.auto_parameters").value(false)).andExpect(jsonPath("$.api_key").doesNotExist())
            .andRespond(withSuccess(results(), MediaType.APPLICATION_JSON));
        var sources = client.search("Cà phê honey khác washed thế nào?");
        assertThat(sources).hasSize(1); assertThat(sources.getFirst().id()).isEqualTo("T1"); server.verify();
    }
    @Test void privateQueriesAndMissingKeyMakeNoRequest() {
        for (String query : List.of("đơn hàng SUNI-9001", "cà phê cho me@example.test", "tồn kho SuniCoffee", "api key của tôi"))
            assertThatThrownBy(() -> client.search(query)).isInstanceOf(GeminiClient.Unavailable.class);
        assertThatThrownBy(() -> new TavilyClient("", RestClient.builder()).search("Cà phê honey là gì?"))
            .isInstanceOfSatisfying(GeminiClient.Unavailable.class, ex -> assertThat(ex.failure()).isEqualTo(GeminiClient.Failure.NOT_CONFIGURED));
        server.verify();
    }
    @Test void quotaIsNotRetriedOrExposed() {
        server.expect(anything()).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).body("secret upstream body"));
        assertThatThrownBy(() -> client.search("Cà phê honey là gì?"))
            .isInstanceOfSatisfying(GeminiClient.Unavailable.class, ex -> {
                assertThat(ex.failure()).isEqualTo(GeminiClient.Failure.QUOTA_EXCEEDED);
                assertThat(ex).hasMessage("Gemini unavailable").hasNoCause();
            }); server.verify();
    }
    @Test void timeoutCanRecoverOnce() throws Exception {
        server.expect(anything()).andRespond(withException(new java.net.http.HttpTimeoutException("private detail")));
        server.expect(anything()).andRespond(withSuccess(results(), MediaType.APPLICATION_JSON));
        assertThat(client.search("Cà phê honey là gì?")).hasSize(1); server.verify();
    }
    @Test void persistentFailureStopsAfterTwoAttempts() {
        server.expect(anything()).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        server.expect(anything()).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        assertThatThrownBy(() -> client.search("Cà phê honey là gì?")).isInstanceOf(GeminiClient.Unavailable.class); server.verify();
    }
    @Test void limitsSnippetLength() throws Exception {
        server.expect(anything()).andRespond(withSuccess(mapper.writeValueAsString(Map.of("results", List.of(
            Map.of("url", "https://example.org", "title", "Source", "content", "a".repeat(9000))))), MediaType.APPLICATION_JSON));
        assertThat(client.search("Cà phê honey là gì?").getFirst().content()).hasSize(4000); server.verify();
    }
    @Test void emptyAndMalformedResultsAreDifferent() {
        server.expect(anything()).andRespond(withSuccess("{\"results\":[]}", MediaType.APPLICATION_JSON));
        server.expect(anything()).andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));
        assertThat(client.search("Cà phê honey là gì?")).isEmpty();
        assertThatThrownBy(() -> client.search("Cà phê honey là gì?")).isInstanceOf(GeminiClient.Unavailable.class); server.verify();
    }
}
