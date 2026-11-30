package vn.sunicoffee.chat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.*;

final class TavilyAnswer {
    private TavilyAnswer() {}
    static ChatReply parse(JsonNode response, List<TavilyClient.Source> sources) {
        if (response.path("status").asText().equals("INSUFFICIENT"))
            return ChatReply.of("INSUFFICIENT", "Các nguồn tìm được chưa đủ căn cứ để trả lời chính xác câu hỏi này.");
        var statements = response.path("statements");
        if (!response.path("status").asText().equals("ANSWER") || !statements.isArray() || statements.isEmpty() || statements.size() > 6)
            throw new GeminiClient.Unavailable(GeminiClient.Failure.INVALID_RESPONSE);
        var allowed = new LinkedHashMap<String, TavilyClient.Source>();
        sources.forEach(s -> allowed.put(s.id(), s));
        var citations = new LinkedHashMap<String, ChatReply.Citation>();
        var answer = new StringBuilder("Tham khảo từ web:\n");
        for (var statement : statements) {
            String text = statement.path("text").asText();
            var refs = statement.path("sourceIds");
            if (text.isBlank() || text.length() > 3000 || !refs.isArray() || refs.isEmpty() || refs.size() > sources.size()
                || text.matches("(?is).*(https?://|www\\.|\\[T[0-9]+\\]).*"))
                throw new GeminiClient.Unavailable(GeminiClient.Failure.INVALID_RESPONSE);
            var labels = new LinkedHashSet<String>();
            for (var ref : refs) {
                var source = allowed.get(ref.asText());
                if (source == null) throw new GeminiClient.Unavailable(GeminiClient.Failure.INVALID_RESPONSE);
                citations.putIfAbsent(source.id(), new ChatReply.Citation(source.id(), "["+source.id()+"] "+source.title(), source.url()));
                labels.add("[" + source.id() + "]");
            }
            answer.append(text.strip()).append(" ").append(String.join("", labels)).append("\n");
        }
        if (answer.length() > 6000) throw new GeminiClient.Unavailable(GeminiClient.Failure.INVALID_RESPONSE);
        return new ChatReply("ANSWER", answer.toString().strip(), List.copyOf(citations.values()));
    }
}
