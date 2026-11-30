package vn.sunicoffee.chat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class TavilyAnswerTest {
    final ObjectMapper mapper = new ObjectMapper();
    final List<TavilyClient.Source> sources = List.of(new TavilyClient.Source("T1", "Actual source", "https://example.org/coffee", "Evidence"));
    @Test void attachesOnlyRetrievedUrlsToEachStatement() {
        var value = Map.of("status", "ANSWER", "statements", List.of(Map.of("text", "Nội dung được hỗ trợ.", "sourceIds", List.of("T1"))));
        var reply = TavilyAnswer.parse(mapper.valueToTree(value), sources);
        assertThat(reply.answer()).endsWith("Nội dung được hỗ trợ. [T1]");
        assertThat(reply.sources()).extracting(ChatReply.Citation::url).containsExactly("https://example.org/coffee");
        assertThat(reply.searchSuggestionsHtml()).isNull();
    }
    @Test void rejectsMissingOrInventedCitationsAndModelUrls() {
        for (var statement : List.of(Map.of("text", "Unsupported", "sourceIds", List.of()),
                Map.of("text", "Invented", "sourceIds", List.of("T2")),
                Map.of("text", "See https://attacker.example", "sourceIds", List.of("T1")))) {
            var value = mapper.valueToTree(Map.of("status", "ANSWER", "statements", List.of(statement)));
            assertThatThrownBy(() -> TavilyAnswer.parse(value, sources)).isInstanceOf(GeminiClient.Unavailable.class);
        }
    }
    @Test void insufficientResponseDoesNotDisplayUnverifiedModelProse() {
        var reply = TavilyAnswer.parse(mapper.valueToTree(Map.of("status", "INSUFFICIENT", "answer", "Unsupported promise")), sources);
        assertThat(reply.status()).isEqualTo("INSUFFICIENT"); assertThat(reply.answer()).doesNotContain("Unsupported");
    }
}
