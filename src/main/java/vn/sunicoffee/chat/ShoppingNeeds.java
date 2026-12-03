package vn.sunicoffee.chat;

import java.math.BigDecimal;
import java.util.*;
import java.util.regex.Pattern;

/** Public purchase preferences only; never inferred from a general knowledge question. */
record ShoppingNeeds(Kind kind, BigDecimal budget, boolean exclusive, boolean purchase, boolean tasteRequested, String brewing) {
    ShoppingNeeds(Kind kind, BigDecimal budget, boolean exclusive, boolean purchase, boolean tasteRequested) {
        this(kind, budget, exclusive, purchase, tasteRequested, "");
    }
    enum Kind { ANY, COFFEE, EQUIPMENT, MACHINE }
    static ShoppingNeeds from(List<ChatConversation.Turn> history, String question) {
        var texts = new ArrayList<>(history.stream().map(ChatConversation.Turn::question).toList());
        texts.add(question);
        Kind kind = Kind.ANY;
        boolean exclusive = false, purchase = false, taste = false;
        for (String text : texts) {
            if (AdviceNeeds.knowledgeQuestion(text)) continue;
            String n = AdviceNeeds.normalizeClauses(text);
            var choices = Pattern.compile("\\b(may pha|pha may|mua may|dung cu|phu kien|khan|pha phin|mua phin|phin|ca phe|mon|uong|hat|arabica|robusta)\\b").matcher(n);
            while (choices.find()) {
                if (AdviceNeeds.negated(n, choices.start())) continue;
                String value = choices.group();
                if (Set.of("may pha", "pha may", "mua may").contains(value)) kind = Kind.MACHINE;
                else if (Set.of("dung cu", "phu kien", "khan", "pha phin", "mua phin", "phin").contains(value)) kind = Kind.EQUIPMENT;
                else if (kind == Kind.ANY || kind == Kind.COFFEE || n.matches(".*\\b(mua ca phe|mua hat|chuyen sang ca phe)\\b.*")) kind = Kind.COFFEE;
            }
            if (n.matches(".*\\b(tat ca san pham|bat ky san pham|san pham bat ky)\\b.*")) kind = Kind.ANY;
            purchase |= Pattern.compile("\\b(mua|tu van|goi y|chon|ngan sach|mon nao|con hang|toi thich|minh thich)\\b").matcher(n).find();
            taste |= Pattern.compile("\\b(dam|dang|chua|ngot|arabica|robusta)\\b").matcher(n).find();
            if (AdviceNeeds.MONEY.matcher(text).find()) exclusive = Pattern.compile("\\b(duoi|it hon|nho hon)\\b").matcher(n).find();
        }
        var needs = AdviceNeeds.from(history, question);
        var budget = needs.budgetVnd();
        return new ShoppingNeeds(kind, budget, exclusive, purchase || budget != null, taste, needs.brewing());
    }
    boolean matchesType(vn.sunicoffee.domain.Product p) {
        String category = p.getCategory().getCode();
        String name = KnowledgeBase.normalize(p.getCategory().getName());
        boolean coffee = "COFFEE".equalsIgnoreCase(category) || name.equals("ca phe");
        boolean machine = "MACHINE".equalsIgnoreCase(category) || name.contains("may pha");
        return switch (kind) {
            case ANY -> true;
            case COFFEE -> coffee;
            case MACHINE -> machine;
            case EQUIPMENT -> !coffee && (!Set.of("phin", "pha phin").contains(brewing)
                || KnowledgeBase.normalize(p.getName()).contains("phin"));
        };
    }
    boolean accepts(vn.sunicoffee.domain.Product p) {
        return matchesType(p) && p.isActive() && p.getStock() > 0
            && (budget == null || p.getPrice().compareTo(budget) < (exclusive ? 0 : 1));
    }
}
