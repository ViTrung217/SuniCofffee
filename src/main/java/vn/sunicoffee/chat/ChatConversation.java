package vn.sunicoffee.chat;

import java.util.*;

/** Server-owned, bounded public-knowledge history. Never stores order/database replies. */
public final class ChatConversation {
    public record Turn(String question, String answer) {}
    private final ArrayDeque<Turn> turns = new ArrayDeque<>();
    private final ArrayDeque<Turn> preferences = new ArrayDeque<>();
    public List<Turn> preferences() { return List.copyOf(preferences); }
    public void rememberPreferences(String question) {
        preferences.addLast(new Turn(ChatPrivacy.redact(question), ""));
        while (preferences.size() > 6) preferences.removeFirst();
    }
    public List<Turn> history() { return List.copyOf(turns); }
    public void remember(String question, String answer) {
        turns.addLast(new Turn(question, answer));
        while (turns.size() > 6) turns.removeFirst();
    }
    public void clear() { turns.clear(); preferences.clear(); }
}
