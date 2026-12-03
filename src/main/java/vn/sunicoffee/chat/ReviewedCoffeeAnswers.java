package vn.sunicoffee.chat;

import java.util.*;

/** Immutable cache of exact FAQ answers extracted from the reviewed reference baseline.
 * No generated answers, store facts, personal questions or conversational output enter this cache.
 * Refreshes with the knowledge resource on application restart; no cross-user data is stored.
 */
final class ReviewedCoffeeAnswers {
    private final Map<String, ChatReply> answers;
    private final KnowledgeBase knowledge;
    ReviewedCoffeeAnswers(KnowledgeBase knowledge) {
        this.knowledge = knowledge;
        var aliases = Map.of(
            "French press nên xay cỡ nào?", List.of("PC07"),
            "Pha French press dùng bao nhiêu cà phê và nước?", List.of("PC06"),
            "Nhiệt độ nước pha French press bao nhiêu?", List.of("PC08"),
            "Pha French press trong bao lâu?", List.of("PC09", "PC10"));
        var built = new HashMap<String, ChatReply>();
        aliases.forEach((question, ids) -> {
            var entries = knowledge.entriesForSource("SRC05").stream().filter(e -> ids.contains(e.id())).toList();
            if (entries.size() == ids.size()) built.put(KnowledgeBase.normalize(question), new ChatReply("ANSWER",
                "Theo hướng dẫn tham khảo của Blue Bottle: " + entries.stream().map(KnowledgeBase.Entry::content)
                    .collect(java.util.stream.Collectors.joining(" ")), knowledge.citations(ids)));
        });
        answers = Map.copyOf(built);
    }
    ChatReply answer(String question) {
        if (!ChatPrivacy.redact(question).equals(question)) return null;
        var cached = answers.get(KnowledgeBase.normalize(question));
        if (cached != null) return cached;
        var entries = knowledge.referenceEntries(question);
        if (entries.isEmpty()) return null;
        var ids = entries.stream().map(KnowledgeBase.Entry::id).toList();
        String text = "Thông tin từ tài liệu tham khảo:\n" + entries.stream()
            .map(e -> "• " + e.content()).collect(java.util.stream.Collectors.joining("\n"));
        if (ids.contains("SP01")) text += "\nVì Picopresso không tự đun, bạn cần chuẩn bị nước nóng riêng.";
        return new ChatReply("ANSWER", text, knowledge.citations(ids));
    }
}
