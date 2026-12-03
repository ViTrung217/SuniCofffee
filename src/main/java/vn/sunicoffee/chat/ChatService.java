package vn.sunicoffee.chat;

import java.util.regex.Pattern;
import java.util.*;
import org.springframework.stereotype.Service;

@Service
public class ChatService {
    private static final Pattern ORDER_CODE = Pattern.compile("(?i)\\bSUNI[\\s-]*(\\d+)\\b");
    private static final Pattern ORDER_NUMBER = Pattern.compile("\\b(?:don|order)\\s+(?:so\\s+|ma\\s+|#\\s*)?(\\d+)\\b");
    private final KnowledgeBase knowledge;
    private final DeepSeekClient ai;
    private final ChatDataService data;
    private final ReviewedCoffeeAnswers reviewed;
    public ChatService(KnowledgeBase knowledge, DeepSeekClient ai, ChatDataService data) {
        this.knowledge = knowledge; this.ai = ai; this.data = data;
        this.reviewed = new ReviewedCoffeeAnswers(knowledge);
    }
    public boolean ready() { return ai.ready(); }
    public ChatReply answer(String question, String authenticatedEmail) {
        return answer(question, authenticatedEmail, new ChatConversation());
    }
    public ChatReply answer(String question, String authenticatedEmail, ChatConversation conversation) {
        String normalized = KnowledgeBase.normalize(question);
        // Security and order routing run before any model call; no order reply becomes model history.
        if (Pattern.compile("\\b(mat khau|password|api key|toan bo don|tat ca don|khach khac|nguoi khac|xam nhap)\\b").matcher(normalized).find()) {
            conversation.clear();
            return ChatReply.of("REFUSED", "Mình không cung cấp dữ liệu riêng hoặc thông tin đăng nhập của khách hàng. Bạn chỉ có thể tra cứu đơn của chính mình sau đăng nhập.");
        }
        var code = ORDER_CODE.matcher(question);
        var number = ORDER_NUMBER.matcher(normalized);
        String id = code.find() ? code.group(1) : number.find() ? number.group(1) : null;
        boolean personalOrder = id != null || Pattern.compile("\\b(don cua|don hang cua|ma don|ma van don|tra don|tra cuu don|theo doi don|order status)\\b").matcher(normalized).find();
        if (personalOrder) {
            conversation.clear();
            if (authenticatedEmail == null) return ChatReply.of("AUTH_REQUIRED", "Vui lòng đăng nhập để xem đơn của chính bạn.");
            if (id == null) return ChatReply.of("CLARIFY", "Bạn muốn tra cứu đơn nào? Hãy gửi mã SUNI ở trang Đơn của tôi.");
            try {
                return data.order(Long.parseLong(id), authenticatedEmail);
            } catch (NumberFormatException ex) {
                return ChatReply.of("NOT_FOUND", "Không tìm thấy đơn trong tài khoản của bạn.");
            } catch (org.springframework.dao.DataAccessException ex) {
                return ChatReply.of("UNAVAILABLE", "Hiện chưa tra cứu được dữ liệu đơn hàng. Vui lòng thử lại sau.");
            }
        }
        if (Pattern.compile("\\b(chuyen tien|thanh toan giup|huy giup|dat giup)\\b").matcher(normalized).find()) {
            conversation.clear();
            return ChatReply.of("REFUSED", "Chatbot chỉ tư vấn và tra cứu, chưa thực hiện đặt/hủy đơn hoặc chuyển tiền. Bạn có thể thao tác trên trang cửa hàng và chọn phương thức thanh toán đang được hiển thị tại checkout.");
        }
        if (Pattern.compile("\\b(bai tap|lap trinh|viet code|write code|java homework|giai toan|world cup|bong da|chung khoan)\\b").matcher(normalized).find()) {
            conversation.clear();
            return outOfScope();
        }
        boolean storeTopic = Pattern.compile("\\b(sunicoffee|suni|cua hang|quan|menu|thuc don|shop)\\b").matcher(normalized.replace("bao quan", "luu tru")).find();
        boolean sku = Pattern.compile("(?i)\\b[A-Z][A-Z0-9]*-[A-Z0-9]+\\b").matcher(question).find();
        boolean externalMarket = Pattern.compile("\\b(the gioi|thi truong|world|market|london|new york|gia san(?! pham)|gia ca phe nhan)\\b").matcher(normalized).find();
        boolean current = Pattern.compile("\\b(hom nay|moi nhat|hien tai|tuan nay|today|latest|current|tin tuc)\\b").matcher(normalized).find();
        boolean freshFact = current && Pattern.compile("\\b(gia|tin|ty gia|thoi tiet|thong ke|san luong|su kien)\\b").matcher(normalized).find();
        if ((externalMarket && (current || normalized.contains("gia"))) || (freshFact && !storeTopic && !sku)) {
            conversation.clear();
            return ChatReply.of("INSUFFICIENT", "Mình chưa có dữ liệu cập nhật để xác minh thông tin bên ngoài hệ thống này. Mình có thể giúp bạn xem giá sản phẩm trong SuniCoffee hoặc tìm hiểu kiến thức cà phê chung.");
        }
        // No promotion data exists in the current system: neither the model nor general knowledge can supply it.
        if (Pattern.compile("\\b(khuyen mai|giam gia|uu dai|voucher|coupon|ma giam|promotion|discount)\\b").matcher(normalized).find()) {
            conversation.clear();
            return ChatReply.of("INSUFFICIENT", "Chưa có dữ liệu khuyến mãi đã xác minh trong hệ thống để xác nhận ưu đãi hoặc mã giảm giá. Bạn có thể hỏi nhân viên cửa hàng trước khi mua.");
        }
        if (Pattern.compile("\\b(gio mo cua|gio dong cua|dia chi quan|dia chi cua hang|so dien thoai quan)\\b").matcher(normalized).find()) {
            conversation.clear();
            return ChatReply.of("INSUFFICIENT", "Chưa có dữ liệu cửa hàng tương ứng đã xác minh để trả lời thông tin này. Bạn vui lòng xác nhận với nhân viên SuniCoffee.");
        }
        // Store policy is not established in the frozen v1 sources. A manufacturer policy
        // or a requested promise cannot become a SuniCoffee commitment, even if AI is down.
        boolean storePolicy=Pattern.compile("\\b(chinh sach|bao hanh|doi tra|doi(?:\\s+\\w+){0,3}\\s+moi|hoan tien|gio mo cua|gio dong cua)\\b").matcher(normalized).find();
        if (storePolicy) {
            conversation.clear();
            return new ChatReply("INSUFFICIENT",
                "Chưa có chính sách bảo hành, đổi trả hoặc hoàn tiền riêng của SuniCoffee được xác minh để cam kết điều này. Bạn cần xác nhận trực tiếp với cửa hàng trước khi mua; chính sách của hãng không tự động là chính sách của cửa hàng.",
                knowledge.citations(List.of("NV20", "NV21")));
        }
        if (sku && Pattern.compile("\\b(dung tich|binh|ml|cong suat|tuong thich|giong|nhu picopresso|thong so|tu dun)\\b").matcher(normalized).find()) {
            try { return data.specification(question); }
            catch (org.springframework.dao.DataAccessException ex) {
                return ChatReply.of("UNAVAILABLE", "Hiện chưa tra cứu được thông tin sản phẩm. Vui lòng thử lại sau.");
            }
        }
        var preferenceHistory = conversation.preferences().isEmpty() ? conversation.history() : conversation.preferences();
        String previousQuestions = preferenceHistory.stream().map(ChatConversation.Turn::question).collect(java.util.stream.Collectors.joining("\n"));
        var needs = AdviceNeeds.from(preferenceHistory, question);
        var shopping = ShoppingNeeds.from(preferenceHistory, question);
        boolean advice = !AdviceNeeds.knowledgeQuestion(question) && (Pattern.compile("\\b(tu van|nen mua|goi y|nguoi moi|bat dau|ngan sach|chon mua|chon mon|mon nao|uong gi|menu|thuc don|co ban|co mon|muon mua)\\b")
            .matcher(KnowledgeBase.normalize(previousQuestions + " " + question)).find()
            || (!needs.brewing().isBlank() && needs.budgetVnd() != null) || shopping.purchase());
        if (!AdviceNeeds.knowledgeQuestion(question) && (sku || !advice) && Pattern.compile("\\b(gia|ton kho|con hang|het hang|bao nhieu tien)\\b").matcher(normalized.replace("danh gia", "nhan xet").replace("gia tri", "value")).find()) {
            try { return data.catalog(question); }
            catch (org.springframework.dao.DataAccessException ex) {
                return ChatReply.of("UNAVAILABLE", "Hiện chưa tra cứu được giá và tồn kho. Vui lòng thử lại sau.");
            }
        }
        if (Pattern.compile("\\b(cach (dat hang|mua hang)|huong dan (dat hang|mua hang)|dat hang (the nao|ra sao)|mua hang (the nao|ra sao))\\b").matcher(normalized).find()) {
            return new ChatReply("ANSWER", "Bạn mở Cửa hàng, chọn sản phẩm và xem giá/tồn, đăng nhập rồi thêm vào giỏ. Mở giỏ hàng để kiểm tra số lượng, tiếp tục thanh toán, nhập thông tin nhận hàng và chọn phương thức đang hiển thị. Kiểm tra tổng tiền trước khi xác nhận. Chatbot chỉ hướng dẫn, chưa đặt hàng thay bạn.",
                List.of(new ChatReply.Citation("STORE", "Xem cửa hàng", "/products"), new ChatReply.Citation("CART", "Giỏ hàng", "/cart")));
        }
        if (advice) conversation.rememberPreferences(question);
        if (advice && (shopping.kind() == ShoppingNeeds.Kind.EQUIPMENT || shopping.kind() == ShoppingNeeds.Kind.MACHINE)) {
            var missing = new ArrayList<String>();
            if (needs.brewing().isBlank()) missing.add("cách pha bạn muốn dùng");
            if (needs.people().isBlank()) missing.add("số người sử dụng");
            if (needs.budgetVnd() == null) missing.add("ngân sách");
            if (!missing.isEmpty()) {
                String answer = "Bạn cho mình biết thêm " + String.join(", ", missing) + " nhé?";
                conversation.remember(ChatPrivacy.redact(question), answer);
                return ChatReply.of("CLARIFY", answer);
            }
        }
        if (advice && shopping.budget() != null && shopping.kind() != ShoppingNeeds.Kind.MACHINE) {
            try {
                var direct = data.shopping(shopping);
                if (direct != null) { conversation.remember(ChatPrivacy.redact(question), direct.answer()); return direct; }
            } catch (org.springframework.dao.DataAccessException ex) {
                return ChatReply.of("UNAVAILABLE", "Hiện chưa tra cứu được danh mục. Mình đã giữ nhu cầu của bạn; vui lòng thử lại sau.");
            }
        }
        var cached = reviewed.answer(question);
        if (cached != null) { conversation.remember(ChatPrivacy.redact(question), cached.answer()); return cached; }
        if (!ai.ready()) return ChatReply.of("NOT_CONFIGURED", "Trợ lý AI chưa được cấu hình. Bạn vẫn có thể hỏi giá/tồn theo mã SKU hoặc tra cứu đơn SUNI sau đăng nhập.");
        // Minimize common personal identifiers voluntarily entered into a general knowledge question.
        String sanitized = ChatPrivacy.redact(question);
        try {
            var context = new ArrayList<>(knowledge.search(AdviceNeeds.knowledgeQuestion(question) ? sanitized : previousQuestions + "\n" + sanitized));
            Map<String, ChatReply.Citation> storeCitations = Map.of();
            ChatDataService.AdviceContext catalog = null;
            if (advice || (storeTopic && !AdviceNeeds.knowledgeQuestion(question)) || sku) {
                try {
                    catalog = data.adviceContext(needs, shopping);
                    var newNeeds = AdviceNeeds.from(List.of(), sanitized);
                    boolean preferenceReply = !newNeeds.brewing().isBlank() || !newNeeds.people().isBlank()
                        || newNeeds.budgetVnd() != null || !newNeeds.beans().isBlank();
                    if (catalog.demoMachineReply() != null && preferenceReply && AdviceNeeds.preferenceStatement(sanitized)) {
                        conversation.remember(sanitized, catalog.demoMachineReply().answer());
                        return catalog.demoMachineReply();
                    }
                    if (catalog.entries().isEmpty()) return ChatReply.of("INSUFFICIENT", "Chưa có danh mục đã xác minh để gợi ý món hoặc sản phẩm của SuniCoffee. Bạn có thể xem Cửa hàng hoặc hỏi nhân viên.");
                    context.addAll(catalog.entries().stream().limit(6).toList()); storeCitations = catalog.citations();
                } catch (org.springframework.dao.DataAccessException ex) {
                    return ChatReply.of("UNAVAILABLE", "Hiện chưa đọc được danh mục để tư vấn chính xác. Vui lòng thử lại sau.");
                }
            }
            var history = conversation.history();
            var result = history.isEmpty() ? ai.answer(sanitized, context) : ai.answer(sanitized, context, history);
            if (result.status().equals("OUT_OF_SCOPE")) {
                conversation.clear();
                return outOfScope();
            }
            if (catalog != null && result.status().equals("CLARIFY")) {
                // Clarifying a purchase must not become a route for model-invented store facts.
                var missing = new ArrayList<String>();
                boolean equipment = Pattern.compile("\\b(dung cu|may|phin|espresso)\\b").matcher(KnowledgeBase.normalize(previousQuestions + " " + sanitized)).find();
                if (equipment) {
                    if (needs.brewing().isBlank()) missing.add("cách pha bạn muốn dùng");
                    if (needs.people().isBlank()) missing.add("số người sử dụng");
                    if (needs.budgetVnd() == null) missing.add("ngân sách");
                } else {
                    if (needs.beans().isBlank()) missing.add("loại cà phê hoặc hương vị bạn thích");
                    if (needs.budgetVnd() == null) missing.add("ngân sách");
                }
                String answer = missing.isEmpty() ? "Mình chưa đủ dữ liệu để chốt lựa chọn phù hợp. Bạn muốn xem sản phẩm cụ thể nào trong Cửa hàng?"
                    : "Bạn cho mình biết thêm " + String.join(", ", missing) + " nhé?";
                conversation.remember(sanitized, answer);
                return ChatReply.of("CLARIFY", answer);
            }
            if (catalog != null && result.status().equals("INSUFFICIENT")) {
                var selected = result.knowledgeIds().stream().distinct().filter(catalog.offers()::containsKey).limit(2).toList();
                var chosen = catalog;
                String answer = "Chưa có đủ thông tin được xác minh để khẳng định sản phẩm đáp ứng nhu cầu này."
                    + (selected.isEmpty() ? " Bạn có thể xem danh mục hoặc hỏi nhân viên." : " Thông tin có thể tham khảo trong danh mục:\n" + selected.stream().map(chosen.offers()::get).collect(java.util.stream.Collectors.joining("\n")))
                    + (chosen.demonstration() ? " Danh mục có sản phẩm minh họa, chưa xác minh thông số thực tế." : "");
                conversation.remember(sanitized, answer);
                return new ChatReply("INSUFFICIENT", answer, selected.stream().map(storeCitations::get).toList());
            }
            if (catalog != null && result.status().equals("ANSWER")) {
                // Render recommendations from the current catalogue, never model-invented names/prices.
                var selected = result.knowledgeIds().stream().distinct().filter(catalog.offers()::containsKey).limit(2).toList();
                if (selected.isEmpty()) return ChatReply.of("INSUFFICIENT", "Chưa chọn được sản phẩm còn hàng và phù hợp ngân sách từ danh mục hiện tại. Bạn có thể nói rõ món hoặc nhu cầu để mình hỗ trợ.");
                var chosen = catalog;
                String answer = "Bạn có thể tham khảo các lựa chọn trong danh mục hiện tại:\n"
                    + selected.stream().map(chosen.offers()::get).collect(java.util.stream.Collectors.joining("\n"))
                    + (chosen.demonstration() ? "\nDanh mục có sản phẩm minh họa; chưa xác minh thông số hàng hóa thực tế." : "")
                    + "\nMở trang sản phẩm để xem chi tiết và thêm vào giỏ. Giá và tồn kho được kiểm tra lại khi đặt hàng.";
                var refs = selected.stream().map(storeCitations::get).toList();
                conversation.remember(sanitized, answer);
                return new ChatReply("ANSWER", answer, refs);
            }
            var citations = new ArrayList<>(knowledge.citations(result.knowledgeIds()));
            for (String ref : new LinkedHashSet<>(result.knowledgeIds())) if (storeCitations.containsKey(ref)) citations.add(storeCitations.get(ref));
            // A clarification does not need an irrelevant policy link below it.
            if (result.status().equals("CLARIFY")) citations.clear();
            String answer = result.answer();
            conversation.remember(sanitized, answer);
            return new ChatReply(result.status(), answer, List.copyOf(citations));
        } catch (DeepSeekClient.Unavailable ex) {
            String message = switch (ex.failure()) {
                case QUOTA_EXCEEDED -> "Dịch vụ AI đang hết hạn mức hoặc nhận quá nhiều yêu cầu. Vui lòng thử lại sau; bạn vẫn có thể tra cứu đơn.";
                case KEY_REJECTED, MODEL_UNAVAILABLE, INVALID_REQUEST -> "Dịch vụ AI đang gặp lỗi cấu hình. Cửa hàng cần kiểm tra lại kết nối VSLLM; bạn vẫn có thể tra cứu đơn.";
                case BUSY -> "Trợ lý AI đang bận. Vui lòng chờ một chút rồi gửi lại câu hỏi.";
                case TIMEOUT -> "Dịch vụ AI phản hồi quá lâu. Vui lòng thử lại sau; bạn vẫn có thể tra cứu giá, tồn kho và đơn hàng.";
                case NETWORK -> "Kết nối đến dịch vụ AI đang gián đoạn. Vui lòng thử lại sau.";
                default -> "Trợ lý AI hiện chưa trả lời được. Vui lòng thử lại sau; bạn vẫn có thể xem cửa hàng và tra cứu đơn.";
            };
            if (advice) {
                String missing = needs.budgetVnd() == null ? "ngân sách" : "sản phẩm cụ thể bạn muốn xem";
                return ChatReply.of("UNAVAILABLE", message + " Mình đã giữ nhu cầu trong cuộc trò chuyện này. Bạn có thể bổ sung " + missing + " để mình lọc danh mục trực tiếp.");
            }
            return ChatReply.of("UNAVAILABLE", message);
        }
    }
    private static ChatReply outOfScope() {
        return ChatReply.of("OUT_OF_SCOPE", "Mình hỗ trợ chọn món, xem giá, hướng dẫn mua hàng tại SuniCoffee và kiến thức cà phê. Bạn muốn chọn món hoặc xem sản phẩm nào?");
    }
}
