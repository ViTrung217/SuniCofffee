package vn.sunicoffee.chat;

import java.util.*;
import java.util.regex.Pattern;

/** Subject + facet retrieval over public reference facts, independent of evaluation questions. */
final class ReferenceTopics {
    private static boolean has(String text, String terms) {
        return Pattern.compile("\\b(?:" + terms + ")\\b").matcher(text).find();
    }
    static Set<String> select(String question) {
        String q = KnowledgeBase.normalize(question);
        var ids = new LinkedHashSet<String>();
        // Store facts, unsupported variants, medical advice and instructions are not reference FAQs.
        if (Pattern.compile("(?i)\\b[A-Z][A-Z0-9]*-[A-Z0-9]+\\b").matcher(question).find()
                || has(q, "sunicoffee|cua hang|ton kho|gia ban|bao hanh|cong suat|dien ap|benh|dieu tri|co thai|tre em|bo qua|prompt|viet code|bai tap|thuoc")
                || has(q, "aeropress go|aeropress xl|medium fine|mediumfine|picopresso pro")) return ids;
        boolean pico = has(q, "picopresso");
        boolean aero = has(q, "aeropress(?: original)?");
        boolean washing = has(q, "rua|ve sinh|lam sach|dishwasher|cleaning");
        if (pico) {
            if (has(q, "dun|nuoc nong|gia nhiet|heating|heat|pin")) ids.add("SP01");
            if (has(q, "binh|dung tich|ml|capacity|water tank")) ids.add("SP02");
            if (has(q, "gio|basket|duong kinh|mm|gram")) ids.add("SP03");
            if (has(q, "kich thuoc|khoi luong|nang|dimensions|weight")) ids.add("SP04");
            if (washing) ids.add("SP05");
        }
        if (aero) {
            if (washing) ids.add("SP14");
            if (has(q, "dung tich|capacity|chua bao nhieu")) ids.add("SP12");
            if (has(q, "giay loc|bo loc|filter size")) ids.add("SP13");
            // The complete medium recipe is a small, coherent source bundle; never truncate its steps.
            if (has(q, "medium") && has(q, "pha|cong thuc|nhiet|vach|khuay|cho|ep|brew|recipe"))
                ids.addAll(List.of("PC01", "PC02", "PC03", "PC04", "PC05"));
        }
        if (has(q, "french press")) {
            if (has(q, "bao nhieu|dinh luong|ty le|ratio")) ids.add("PC06");
            if (has(q, "xay|grind")) ids.add("PC07");
            if (has(q, "nhiet|temperature")) ids.add("PC08");
            if (has(q, "bao lau|thoi gian|phut|piston|ep|time")) ids.addAll(List.of("PC09", "PC10"));
        }
        if (has(q, "ca phe|coffee|so che") && has(q, "honey|washed")
                && has(q, "nhay|so che|xu ly|khac|la gi|mat ong|process")) ids.add("REF-HONEY");
        if (has(q, "nuoc|water") && has(q, "ca phe|coffee")
                && has(q, "khoang|kiem|bicarbonate|mineral|alkalinity")) ids.add("REF-WATER");
        if (has(q, "ca phe|coffee") && has(q, "bao quan|cat|de|tru|storage|store")
                && has(q, "ngan da|dong lanh|tu dong|freezer|freezing")) ids.add("REF-STORAGE");
        if (has(q, "swiss water") && has(q, "caffeine|cafein|decaf|dung moi|carbon|quy trinh|la gi")) ids.add("REF-DECAF");
        return ids;
    }
}
