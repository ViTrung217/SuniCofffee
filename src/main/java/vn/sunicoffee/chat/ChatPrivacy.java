package vn.sunicoffee.chat;


final class ChatPrivacy {
    private ChatPrivacy() {}
    static String redact(String text) {
        // Currency spans are preserved; other digit sequences retain the existing contact redaction.
        var money = AdviceNeeds.MONEY.matcher(text);
        var result = new StringBuilder();
        int end = 0;
        while (money.find()) {
            result.append(contacts(text.substring(end, money.start()))).append(money.group());
            end = money.end();
        }
        return result.append(contacts(text.substring(end))).toString();
    }
    private static String contacts(String text) {
        return text.replaceAll("[\\w.+-]+@[\\w.-]+\\.[A-Za-z]{2,}", "[email đã ẩn]")
            .replaceAll("(?<!\\d)\\+?\\d[\\d .-]{7,}\\d(?!\\d)", "[số liên hệ đã ẩn]");
    }
}
