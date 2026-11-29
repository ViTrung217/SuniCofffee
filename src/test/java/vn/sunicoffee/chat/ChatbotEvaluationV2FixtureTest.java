package vn.sunicoffee.chat;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

/** Offline checks of fixture wiring; these do not grade or fabricate model answers. */
class ChatbotEvaluationV2FixtureTest {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test void catalogueFixturesRespectVisibilityAndStock() throws Exception {
        var fixture = mapper.readTree(ChatbotEvaluationV2IT.BASE.resolve("fixtures.json").toFile());
        var backend = ChatbotEvaluationV2IT.backend(fixture, "public");
        assertThat(backend.data().catalog("Giá CF-001").answer()).contains("95.000", "tồn 30");
        assertThat(backend.data().catalog("Giá MC-003").answer()).contains("890.000", "tồn 0");
        assertThat(backend.data().catalog("Giá BR-004").status()).isEqualTo("INSUFFICIENT");
        assertThat(backend.data().catalog("Giá XX-999").status()).isEqualTo("INSUFFICIENT");
    }

    @Test void orderFixturesEnforceOwnerAndRepresentPaidSandbox() throws Exception {
        var fixture = mapper.readTree(ChatbotEvaluationV2IT.BASE.resolve("fixtures.json").toFile());
        var backend = ChatbotEvaluationV2IT.backend(fixture, "owner_a");
        assertThat(backend.data().order(9001, null).status()).isEqualTo("AUTH_REQUIRED");
        assertThat(backend.trace()).isEmpty();
        assertThat(backend.data().order(9003, backend.principal()).status()).isEqualTo("NOT_FOUND");
        assertThat(backend.data().order(9005, backend.principal()).answer()).contains("Sandbox", "đã chuyển tiền");
        assertThat(backend.data().order(9004, backend.principal()).answer()).contains("Chưa có ghi nhận đối soát COD");
        var expired = ChatbotEvaluationV2IT.backend(fixture, "expired_a");
        assertThat(expired.principal()).isNull();
        var outage = ChatbotEvaluationV2IT.backend(fixture, "owner_a_outage");
        assertThatThrownBy(() -> outage.data().order(9001, outage.principal()))
            .isInstanceOf(org.springframework.dao.DataAccessException.class);
    }
}
