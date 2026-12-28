package dev.chatping;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Recognises lines like "1.25x INFINITY BOOSTER HAS BEEN ACTIVATED!". */
public final class Boosters {
    public static final List<String> TYPES = List.of("resource", "coin", "infinity");
    public static final List<String> MULTIPLIERS = List.of("1.25", "2", "2.5", "3", "5", "8", "10");

    // Must be at the start of a line (an optional [tag] is allowed),
    // so a player typing the sentence in chat can't set off the ping.
    private static final Pattern LINE = Pattern.compile(
            "^[^\\p{L}\\p{N}\\[]*(?:\\[[^\\]]*\\][^\\p{L}\\p{N}]*)?"
                    + "(\\d+(?:[.,]\\d+)?)\\s*[x\u00d7]\\s*(resource|coin|infinity)\\s+boost(?:er)?\\s+has\\s+been\\s+activated",
            Pattern.CASE_INSENSITIVE | Pattern.MULTILINE);

    // Small capital letters for a to z, in order. "x" has no small capital.
    private static final String SMALL_CAPS =
            "\u1d00\u0299\u1d04\u1d05\u1d07\ua730\u0262\u029c\u026a\u1d0a\u1d0b\u029f\u1d0d"
            + "\u0274\u1d0f\u1d18\ua7af\u0280\ua731\u1d1b\u1d1c\u1d20\u1d21x\u028f\u1d22";

    public record Hit(String type, String multiplier) {
        public String key() {
            return type + ":" + multiplier;
        }
    }

    private Boosters() {}

    /** Removes colour codes and turns small capitals into normal letters. */
    public static String plain(String text) {
        StringBuilder out = new StringBuilder();
        for (char c : text.replaceAll("\u00a7.", "").toCharArray()) {
            int letter = SMALL_CAPS.indexOf(c);
            out.append(letter >= 0 ? (char) ('a' + letter) : c);
        }
        return out.toString();
    }

    /** Returns the booster announced in this (already plain) text, or null. */
    public static Hit find(String plain) {
        Matcher m = LINE.matcher(plain);
        if (!m.find()) return null;
        String multiplier = m.group(1).replace(',', '.');
        if (multiplier.endsWith(".0")) multiplier = multiplier.substring(0, multiplier.length() - 2);
        if (!MULTIPLIERS.contains(multiplier)) return null;
        return new Hit(m.group(2).toLowerCase(Locale.ROOT), multiplier);
    }
}
