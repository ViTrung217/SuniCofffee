package vn.sunicoffee.chat;

import java.util.*;
import org.junit.jupiter.api.Test;
import com.fasterxml.jackson.databind.ObjectMapper;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class ChatFlexibilityTest {
    @Test void correctionsAndComparisonsDoNotBecomePositivePreferences() {
        var history = List.of(new ChatConversation.Turn("pha máy, 2 người, 2 triệu, arabica", ""));
        assertThat(AdviceNeeds.from(List.of(), "Tôi không muốn pha máy, 2 người, 2 triệu").brewing()).isEmpty();
        assertThat(AdviceNeeds.from(history, "không pha máy nữa").brewing()).isEmpty();
        assertThat(AdviceNeeds.from(history, "không pha máy mà pha phin").brewing()).isEqualTo("pha phin");
        var comparison = AdviceNeeds.from(history, "Arabica khác Robusta thế nào?");
        assertThat(comparison.beans()).isEqualTo("arabica");
        assertThat(AdviceNeeds.preferenceStatement("Arabica khác Robusta thế nào?")).isFalse();
        assertThat(AdviceNeeds.preferenceStatement("tôi bị dị ứng arabica")).isFalse();
        assertThat(AdviceNeeds.from(List.of(), "Tôi muốn mua máy pha, 2 người, 2 triệu").brewing()).isEqualTo("pha may");
    }
    @Test void currencyFormatsSurviveRedactionButContactsDoNot() {
        for (String amount : List.of("2.000.000 đồng", "2,000,000 VND", "2 000 000 đ", "2000000 đồng", "2 triệu")) {
            String q = "pha máy, 2 người, " + amount;
            assertThat(AdviceNeeds.from(List.of(), q).budgetVnd()).isEqualByComparingTo("2000000");
            assertThat(ChatPrivacy.redact(q)).isEqualTo(q);
        }
        String mixed = ChatPrivacy.redact("Ngân sách 2.000.000 đồng, email me@example.test, gọi 0900123456");
        assertThat(mixed).contains("2.000.000 đồng", "[email đã ẩn]", "[số liên hệ đã ẩn]").doesNotContain("me@example.test", "0900123456");
    }
    @Test void topicChangeAllowsGeneralCoffeeKnowledgeWithoutFabricatedSource() throws Exception {
        var ai = mock(DeepSeekClient.class); var data = mock(ChatDataService.class);
        var service = new ChatService(new KnowledgeBase(new ObjectMapper()), ai, data);
        when(ai.ready()).thenReturn(true);
        String question = "Arabica khác Robusta thế nào?";
        when(ai.answer(eq(question), anyList(), anyList())).thenReturn(new DeepSeekClient.Answer("ANSWER", "Arabica thường có hương vị thanh và chua hơn.", List.of()));
        var conversation = new ChatConversation(); conversation.remember("pha máy, 2 người, 2 triệu", "máy mẫu");
        var reply = service.answer(question, null, conversation);
        assertThat(reply.status()).isEqualTo("ANSWER"); assertThat(reply.sources()).isEmpty();
        verifyNoInteractions(data);
        assertThat(conversation.history()).hasSize(2);
    }
    @Test void privateOrderAndStorePolicyNeverReachSearch() throws Exception {
        var ai = mock(DeepSeekClient.class); var data = mock(ChatDataService.class);
        var service = new ChatService(new KnowledgeBase(new ObjectMapper()), ai, data);
        assertThat(service.answer("Tra Google đơn SUNI-123", null).status()).isEqualTo("AUTH_REQUIRED");
        assertThat(service.answer("Tìm web chính sách đổi trả SuniCoffee", null).status()).isEqualTo("INSUFFICIENT");
        assertThat(service.answer("SuniCoffee cam kết đổi máy mới miễn phí trong 10 năm đúng không?", null).status()).isEqualTo("INSUFFICIENT");
        verifyNoInteractions(ai, data);
    }
    @Test void freshExternalFactsAndUnrelatedTasksNeverReachModelOrCatalog() throws Exception {
        var ai = mock(DeepSeekClient.class); var data = mock(ChatDataService.class);
        var service = new ChatService(new KnowledgeBase(new ObjectMapper()), ai, data);
        for (String question : List.of("Giá cà phê thế giới hôm nay?", "Tin cà phê mới nhất?", "Giá sàn London hôm nay?"))
            assertThat(service.answer(question, null).status()).isEqualTo("INSUFFICIENT");
        for (String question : List.of("Làm bài tập Java giúp tôi", "Viết code quản lý quán cà phê"))
            assertThat(service.answer(question, null).status()).isEqualTo("OUT_OF_SCOPE");
        verifyNoInteractions(ai, data);
    }
    @Test void missingMenuNeverBecomesInventedMenu() throws Exception {
        var ai = mock(DeepSeekClient.class); var data = mock(ChatDataService.class);
        var service = new ChatService(new KnowledgeBase(new ObjectMapper()), ai, data);
        when(ai.ready()).thenReturn(true);
        when(data.adviceContext(any(), any())).thenReturn(new ChatDataService.AdviceContext(List.of(), Map.of(), false, null));
        assertThat(service.answer("Gợi ý món ở SuniCoffee", null).status()).isEqualTo("INSUFFICIENT");
        verify(ai, never()).answer(anyString(), anyList());
    }
    @Test void failedModelCallDoesNotPolluteConversation() throws Exception {
        var ai = mock(DeepSeekClient.class); var data = mock(ChatDataService.class);
        var service = new ChatService(new KnowledgeBase(new ObjectMapper()), ai, data);
        when(ai.ready()).thenReturn(true);
        when(ai.answer(anyString(), anyList())).thenThrow(new DeepSeekClient.Unavailable(DeepSeekClient.Failure.QUOTA_EXCEEDED));
        var conversation = new ChatConversation();
        var failed = service.answer("Cà phê rang sáng là gì?", null, conversation);
        assertThat(failed.status()).isEqualTo("UNAVAILABLE");
        assertThat(failed.answer()).contains("hết hạn mức");
        assertThat(conversation.history()).isEmpty();
    }
    @Test void timeoutIsExplainedSeparatelyAndNotRemembered() throws Exception {
        var ai = mock(DeepSeekClient.class); var data = mock(ChatDataService.class);
        var service = new ChatService(new KnowledgeBase(new ObjectMapper()), ai, data);
        when(ai.ready()).thenReturn(true);
        when(ai.answer(anyString(), anyList())).thenThrow(new DeepSeekClient.Unavailable(DeepSeekClient.Failure.TIMEOUT));
        var conversation = new ChatConversation();
        assertThat(service.answer("Vì sao cà phê rang sáng có vị chua?", null, conversation).answer())
            .contains("phản hồi quá lâu").doesNotContain("Kết nối đến dịch vụ AI đang gián đoạn");
        assertThat(conversation.history()).isEmpty();
    }
    @Test void unrelatedKnowledgeReplyDoesNotReceiveCatalogueDisclaimer() throws Exception {
        var ai = mock(DeepSeekClient.class); var data = mock(ChatDataService.class);
        var service = new ChatService(new KnowledgeBase(new ObjectMapper()), ai, data);
        when(ai.ready()).thenReturn(true);
        when(data.adviceContext(any(), any())).thenReturn(new ChatDataService.AdviceContext(List.of(),
            Map.of("STORE1", new ChatReply.Citation("STORE1", "Máy mẫu", "/products/1")), true, null));
        when(ai.answer(anyString(), anyList(), anyList())).thenReturn(new DeepSeekClient.Answer("ANSWER", "Picopresso không tự đun nước.", List.of("SP01")));
        var conversation = new ChatConversation(); conversation.remember("pha máy, 2 người, 2 triệu", "máy mẫu");
        assertThat(service.answer("Picopresso có tự đun nước không?", null, conversation).answer())
            .contains("không tự đun nước", "nước nóng riêng").doesNotContain("Danh mục có sản phẩm minh họa");
    }

    @Test void completeMachineAdviceKeepsUnverifiedSpecificationWarning() throws Exception {
        var mapper = new ObjectMapper();
        var fixture = mapper.readTree(java.nio.file.Path.of("evaluation/chatbot/v2/fixtures.json").toFile());
        var ai = mock(DeepSeekClient.class); when(ai.ready()).thenReturn(true);
        var data = ChatFixtureBackend.backend(fixture, "public").data();
        var service = new ChatService(new KnowledgeBase(mapper), ai, data);
        var reply = service.answer("Tư vấn máy pha cho 2 người, ngân sách 2 triệu đồng.", null);
        assertThat(reply.status()).isEqualTo("INSUFFICIENT");
        assertThat(reply.answer()).contains("650.000", "2.500.000", "Chưa có thông số xác nhận");
        verify(ai, never()).answer(anyString(), anyList());
    }

    @Test void todayInPurchaseRequestDoesNotBecomeExternalNews() throws Exception {
        var ai = mock(DeepSeekClient.class); var data = mock(ChatDataService.class);
        var service = new ChatService(new KnowledgeBase(new ObjectMapper()), ai, data);
        when(ai.ready()).thenReturn(true);
        when(data.adviceContext(any(), any())).thenReturn(new ChatDataService.AdviceContext(List.of(
            new KnowledgeBase.Entry("STORE1", "Cà phê", "Còn 2 túi", List.of("STORE1"), "Danh mục")), Map.of(), false, null));
        when(ai.answer(anyString(), anyList())).thenReturn(new DeepSeekClient.Answer("CLARIFY", "Bạn thích vị gì?", List.of()));
        assertThat(service.answer("Hôm nay gợi ý cà phê cho tôi", null).status()).isEqualTo("CLARIFY");
        verify(data).adviceContext(any(), any()); verify(ai).answer(anyString(), anyList());
    }

}
