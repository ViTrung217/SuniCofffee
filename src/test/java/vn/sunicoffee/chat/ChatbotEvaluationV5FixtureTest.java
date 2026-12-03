package vn.sunicoffee.chat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class ChatbotEvaluationV5FixtureTest {
    @Test void variantsDoNotMutateOriginalCatalogueOrHistoricalOrders() throws Exception {
        var fixture=new ObjectMapper().readTree(Path.of("evaluation/chatbot/v5/fixtures.json").toFile());
        var original=fixture.toString();
        var empty=ChatbotEvaluationV5IT.variant(fixture,"empty_catalog");
        assertThat(empty.path("products")).isEmpty();
        var changed=ChatbotEvaluationV5IT.variant(fixture,"price_changed");
        assertThat(changed.path("products").get(0).path("price_vnd").asInt()).isEqualTo(125000);
        assertThat(changed.path("products").get(0).path("stock").asInt()).isEqualTo(2);
        assertThat(changed.path("orders").get(0).path("items").get(0).path("unit_price_vnd").asInt()).isEqualTo(95000);
        assertThat(fixture.toString()).isEqualTo(original);
        assertThatThrownBy(()->ChatbotEvaluationV5IT.variant(fixture,"unknown")).isInstanceOf(IllegalArgumentException.class);
    }
}
