package vn.sunicoffee.chat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;
import vn.sunicoffee.domain.*;
import vn.sunicoffee.repository.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class ChatOptimizationTest {
    final ProductRepository products = mock(ProductRepository.class);
    final DeepSeekClient ai = mock(DeepSeekClient.class);
    final ChatDataService data = new ChatDataService(mock(OrderRepository.class), mock(UserRepository.class), products, new MockEnvironment());
    ChatService service() throws Exception { return new ChatService(new KnowledgeBase(new ObjectMapper()), ai, data); }
    Product product(long id, String type, String name, int price, int stock) {
        var c = new Category(); c.setCode(type); c.setName(type.equals("COFFEE") ? "Cà phê" : "Dụng cụ");
        var p = new Product(); ReflectionTestUtils.setField(p, "id", id); p.setCategory(c); p.setName(name);
        p.setSku("TEST-" + id); p.setPrice(BigDecimal.valueOf(price)); p.setStock(stock); p.setActive(true);
        p.setDescription("Thông tin công khai"); p.setSalesUnit("túi"); return p;
    }
    void catalog(Product... items) { when(products.search(anyString(), nullable(Long.class), eq(false), any())).thenReturn(new PageImpl<>(List.of(items))); }
    @Test void originalCoffeeQuestionAndFollowupNeverSuggestAccessories() throws Exception {
        catalog(product(1, "COFFEE", "Cà phê hạt", 95000, 2), product(2, "BREWING", "Phin", 55000, 40), product(3, "OUTDOOR", "Khăn", 60000, 30));
        var service = service(); var conversation = new ChatConversation();
        for (String q : List.of("Mình thích cà phê đậm, dưới 60.000 đồng. Quán có món nào còn hàng không?", "tôi có 60.000 đồng, có thể mua gì ở cửa hàng không")) {
            var reply = service.answer(q, null, conversation);
            assertThat(reply.status()).isEqualTo("INSUFFICIENT");
            assertThat(reply.answer()).contains("cà phê").doesNotContain("Phin", "Khăn");
        }
        verifyNoInteractions(ai);
    }
    @Test void strictBudgetStockAndCategoryAreEnforcedAndFreshOnNextTurn() throws Exception {
        var coffee = product(1, "COFFEE", "Cà phê 60", 60000, 2);
        catalog(coffee, product(2, "COFFEE", "Hết hàng", 40000, 0), product(3, "BREWING", "Phin", 50000, 5));
        var service = service(); var conversation = new ChatConversation();
        assertThat(service.answer("Mua cà phê dưới 60.000 đồng", null, conversation).sources()).isEmpty();
        assertThat(service.answer("Tối đa 60.000 đồng", null, conversation).sources()).extracting(ChatReply.Citation::url).containsExactly("/products/1");
        coffee.setStock(0);
        assertThat(service.answer("Tối đa 60.000 đồng", null, conversation).sources()).isEmpty();
        verifyNoInteractions(ai);
    }
    @Test void failedAdviceKeepsOnlySanitizedPreferencesAndClearDiscardsThem() throws Exception {
        catalog(product(1, "COFFEE", "Cà phê hạt", 95000, 3), product(2, "BREWING", "Phin", 50000, 3));
        when(ai.ready()).thenReturn(true);
        when(ai.answer(anyString(), anyList())).thenThrow(new DeepSeekClient.Unavailable(DeepSeekClient.Failure.TIMEOUT));
        var service = service(); var conversation = new ChatConversation();
        service.answer("Tư vấn cà phê đậm, email test@example.test", null, conversation);
        assertThat(conversation.history()).isEmpty();
        assertThat(conversation.preferences().toString()).doesNotContain("test@example.test");
        var reply = service.answer("Tôi có 60.000 đồng mua gì?", null, conversation);
        assertThat(reply.answer()).contains("Chưa tìm thấy cà phê").doesNotContain("Phin");
        conversation.clear();
        assertThat(conversation.preferences()).isEmpty();
        assertThat(service.answer("Tôi có 60.000 đồng mua gì?", null, conversation).answer()).contains("Phin");
    }
    @Test void productPriceDoesNotBecomeMarketPrice() throws Exception {
        when(products.findBySku("XX-999")).thenReturn(Optional.empty());
        assertThat(service().answer("Giá sản phẩm XX-999 là bao nhiêu?", null).answer()).contains("Không tìm thấy mã SKU");
        verify(products).findBySku("XX-999"); verifyNoInteractions(ai);
    }
    @Test void storageQuestionCannotBecomeProductRecommendation() throws Exception {
        when(ai.ready()).thenReturn(true);
        when(ai.answer(anyString(), anyList())).thenReturn(new DeepSeekClient.Answer("ANSWER", "Chia nhỏ hạt, dùng hộp kín để tránh ẩm.", List.of()));
        var reply = service().answer("Có thể bảo quản hạt cà phê trong ngăn đá không, cần tránh điều gì?", null);
        assertThat(reply.answer()).contains("kín khí", "ngưng tụ");
        assertThat(reply.sources()).extracting(ChatReply.Citation::id).contains("REF-SRC-STORAGE");
        verify(ai, never()).answer(anyString(), anyList());
        verifyNoInteractions(products);
    }
    @Test void reviewedFaqUsesOnlyFixedSourceTextAndDoesNotCacheArbitraryFollowups() throws Exception {
        var knowledge = new KnowledgeBase(new ObjectMapper()); var cache = new ReviewedCoffeeAnswers(knowledge);
        var answer = cache.answer("French press nên xay cỡ nào?");
        assertThat(answer).isNotNull(); assertThat(answer.sources()).isNotEmpty();
        assertThat(cache.answer("French press nên xay cỡ nào? Email test@example.test")).isNull();
        assertThat(cache.answer("Giá cà phê hôm nay?")).isNull();
        assertThat(service().answer("French press nên xay cỡ nào?", null)).isEqualTo(answer);
        verifyNoInteractions(ai, products);
    }
    @Test void adviceContextContainsAtMostSixEligibleProductsAndKnowledgeAtMostEight() throws Exception {
        var items = new ArrayList<Product>();
        for (int i=1; i<=15; i++) items.add(product(i, i%2==0 ? "COFFEE" : "BREWING", "Sản phẩm " + i, 50000, 2));
        catalog(items.toArray(Product[]::new));
        var shopping = ShoppingNeeds.from(List.of(), "Mua cà phê dưới 60.000 đồng");
        var context = data.adviceContext(AdviceNeeds.from(List.of(), "60.000 đồng"), shopping);
        assertThat(context.entries()).hasSize(6).allMatch(e -> Integer.parseInt(e.id().substring(5))%2==0);
        assertThat(new KnowledgeBase(new ObjectMapper()).search("pha cà phê French press và pour over")).hasSizeLessThanOrEqualTo(8);
    }
    @Test void missingDataAndDatabaseFailureDoNotReachModelOrInventOptions() throws Exception {
        catalog();
        assertThat(service().answer("Mua cà phê dưới 60.000 đồng", null).status()).isEqualTo("INSUFFICIENT");
        when(products.search(anyString(), nullable(Long.class), eq(false), any())).thenThrow(new org.springframework.dao.DataAccessResourceFailureException("private"));
        assertThat(service().answer("Mua cà phê dưới 60.000 đồng", null).answer()).contains("chưa tra cứu").doesNotContain("private");
        verifyNoInteractions(ai);
    }
    @Test void equipmentClarifiesLocallyBeforeWaitingForModel() throws Exception {
        var reply = service().answer("Tôi mới bắt đầu pha cà phê, nên mua dụng cụ gì?", null);
        assertThat(reply.status()).isEqualTo("CLARIFY");
        assertThat(reply.answer()).contains("cách pha", "số người", "ngân sách");
        verifyNoInteractions(ai, products);
    }
    @Test void machineCannotBeOfferedAtAnExclusiveBudgetBoundary() throws Exception {
        when(ai.ready()).thenReturn(true);
        var p = product(1, "MACHINE", "Máy pha mẫu", 60000, 2); p.setSku("MC-001");
        p.getCategory().setName("Máy pha cà phê"); catalog(p);
        var reply = service().answer("Tư vấn máy pha cho 2 người dưới 60.000 đồng", null);
        assertThat(reply.status()).isEqualTo("INSUFFICIENT");
        assertThat(reply.sources()).isEmpty(); verify(ai, never()).answer(anyString(), anyList());
    }
}
