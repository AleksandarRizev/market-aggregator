package com.aleksandar.marketaggregator.util;

import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

public final class TextNormalizer {

    private static final Locale MK = Locale.forLanguageTag("mk");

    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    private static final Pattern NON_SLUG = Pattern.compile("[^a-z0-9]+");

    private static final Map<Character, String> CYR_TO_LAT = Map.ofEntries(
            Map.entry('А', "A"), Map.entry('Б', "B"), Map.entry('В', "V"), Map.entry('Г', "G"),
            Map.entry('Д', "D"), Map.entry('Ѓ', "GJ"), Map.entry('Е', "E"), Map.entry('Ж', "ZH"),
            Map.entry('З', "Z"), Map.entry('Ѕ', "DZ"), Map.entry('И', "I"), Map.entry('Ј', "J"),
            Map.entry('К', "K"), Map.entry('Л', "L"), Map.entry('Љ', "LJ"), Map.entry('М', "M"),
            Map.entry('Н', "N"), Map.entry('Њ', "NJ"), Map.entry('О', "O"), Map.entry('П', "P"),
            Map.entry('Р', "R"), Map.entry('С', "S"), Map.entry('Т', "T"), Map.entry('Ќ', "KJ"),
            Map.entry('У', "U"), Map.entry('Ф', "F"), Map.entry('Х', "H"), Map.entry('Ц', "C"),
            Map.entry('Ч', "CH"), Map.entry('Џ', "DZH"), Map.entry('Ш', "SH"),
            Map.entry('Ћ', "C"), Map.entry('Ђ', "DJ"), Map.entry('Й', "J"), Map.entry('Щ', "SHT"),
            Map.entry('Ъ', "A"), Map.entry('Ь', ""), Map.entry('Ю', "JU"), Map.entry('Я', "JA"),
            Map.entry('Ы', "Y"), Map.entry('Э', "E"), Map.entry('Ё', "E"), Map.entry('І', "I"));

    private static final Map<Character, Character> LATIN_LOOKALIKES = Map.ofEntries(
            Map.entry('A', 'А'), Map.entry('B', 'В'), Map.entry('C', 'С'), Map.entry('E', 'Е'),
            Map.entry('H', 'Н'), Map.entry('J', 'Ј'), Map.entry('K', 'К'), Map.entry('M', 'М'),
            Map.entry('O', 'О'), Map.entry('P', 'Р'), Map.entry('T', 'Т'), Map.entry('X', 'Х'),
            Map.entry('Y', 'У'),
            Map.entry('a', 'а'), Map.entry('c', 'с'), Map.entry('e', 'е'), Map.entry('j', 'ј'),
            Map.entry('o', 'о'), Map.entry('p', 'р'), Map.entry('x', 'х'), Map.entry('y', 'у'));

    private static final String[][] LAT_TO_CYR = {
            {"dzh", "џ"}, {"dz", "ѕ"}, {"zh", "ж"}, {"ch", "ч"}, {"sh", "ш"}, {"gj", "ѓ"}, {"kj", "ќ"},
            {"lj", "љ"}, {"nj", "њ"}, {"a", "а"}, {"b", "б"}, {"c", "ц"}, {"d", "д"}, {"e", "е"},
            {"f", "ф"}, {"g", "г"}, {"h", "х"}, {"i", "и"}, {"j", "ј"}, {"k", "к"}, {"l", "л"},
            {"m", "м"}, {"n", "н"}, {"o", "о"}, {"p", "п"}, {"q", "к"}, {"r", "р"}, {"s", "с"},
            {"t", "т"}, {"u", "у"}, {"v", "в"}, {"w", "в"}, {"x", "кс"}, {"y", "ј"}, {"z", "з"}};

    private TextNormalizer() {
    }

    public static String upper(String text) {
        return text == null ? null : text.toUpperCase(MK);
    }

    public static String lower(String text) {
        return text == null ? null : text.toLowerCase(MK);
    }

    public static String collapseWhitespace(String text) {
        if (text == null) {
            return null;
        }
        return WHITESPACE.matcher(text.replace(' ', ' ')).replaceAll(" ").trim();
    }

    private static final String LEGACY_SYMBOLS = "[{]}\\|^~@`";
    private static final String LEGACY_CYRILLIC = "ШШЌЌЃЃЧЧЖЖ";
    private static final String LEGACY_LATIN = "ŠŠĆĆĐĐČČŽŽ";
    private static final Pattern STRAY_QUESTION_MARKS = Pattern.compile("\\s*\\?+\\s*");

    public static String repairLegacyEncoding(String text) {
        if (text == null || text.isEmpty() || !containsLegacySymbol(text)) {
            return text;
        }
        StringBuilder sb = new StringBuilder(text);
        for (int i = 0; i < sb.length(); i++) {
            int index = LEGACY_SYMBOLS.indexOf(sb.charAt(i));
            if (index < 0) {
                continue;
            }
            char previous = i > 0 ? sb.charAt(i - 1) : ' ';
            char next = i + 1 < sb.length() ? sb.charAt(i + 1) : ' ';
            char neighbour = Character.isLetter(previous) ? previous : next;
            boolean upper;
            if (Character.isLetter(neighbour)) {
                boolean wordStart = !Character.isLetter(previous);
                upper = wordStart || (Character.isUpperCase(previous) && !Character.isLowerCase(next));
            } else if (next == '.' || sb.charAt(i) == '`') {
                neighbour = nearestLetter(sb, i);
                if (neighbour == 0) {
                    continue;
                }
                upper = true;
            } else {
                continue;
            }
            char letter = (isCyrillic(neighbour) ? LEGACY_CYRILLIC : LEGACY_LATIN).charAt(index);
            sb.setCharAt(i, upper ? letter : Character.toLowerCase(letter));
        }
        String repaired = STRAY_QUESTION_MARKS.matcher(sb).replaceAll(" ");
        return WHITESPACE.matcher(repaired).replaceAll(" ").trim();
    }

    private static char nearestLetter(CharSequence text, int position) {
        for (int distance = 1; distance < text.length(); distance++) {
            int before = position - distance;
            int after = position + distance;
            if (before >= 0 && Character.isLetter(text.charAt(before))) {
                return text.charAt(before);
            }
            if (after < text.length() && Character.isLetter(text.charAt(after))) {
                return text.charAt(after);
            }
        }
        return 0;
    }

    private static boolean containsLegacySymbol(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '?' || LEGACY_SYMBOLS.indexOf(c) >= 0) {
                return true;
            }
        }
        return false;
    }

    public static boolean isCyrillic(char c) {
        return Character.UnicodeBlock.of(c) == Character.UnicodeBlock.CYRILLIC;
    }

    public static String fixMixedScript(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        StringBuilder result = new StringBuilder(text.length());
        int wordStart = -1;
        for (int i = 0; i <= text.length(); i++) {
            boolean letter = i < text.length() && Character.isLetter(text.charAt(i));
            if (letter && wordStart < 0) {
                wordStart = i;
            } else if (!letter && wordStart >= 0) {
                result.append(fixWord(text.substring(wordStart, i)));
                wordStart = -1;
            }
            if (!letter && i < text.length()) {
                result.append(text.charAt(i));
            }
        }
        return result.toString();
    }

    private static String fixWord(String word) {
        boolean hasCyrillic = false;
        for (int i = 0; i < word.length(); i++) {
            if (isCyrillic(word.charAt(i))) {
                hasCyrillic = true;
                break;
            }
        }
        if (!hasCyrillic) {
            return word;
        }
        StringBuilder sb = new StringBuilder(word.length());
        for (int i = 0; i < word.length(); i++) {
            char c = word.charAt(i);
            Character replacement = LATIN_LOOKALIKES.get(c);
            sb.append(replacement != null ? replacement : c);
        }
        return sb.toString();
    }

    public static String cyrillicToLatin(String text) {
        if (text == null) {
            return null;
        }
        String upper = upper(text);
        StringBuilder sb = new StringBuilder(upper.length() + 8);
        for (int i = 0; i < upper.length(); i++) {
            char c = upper.charAt(i);
            String mapped = CYR_TO_LAT.get(c);
            sb.append(mapped != null ? mapped : String.valueOf(c));
        }
        return sb.toString();
    }

    public static String latinToCyrillic(String text) {
        if (text == null) {
            return null;
        }
        String s = text.toLowerCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder(s.length());
        int i = 0;
        outer:
        while (i < s.length()) {
            for (String[] pair : LAT_TO_CYR) {
                if (s.startsWith(pair[0], i)) {
                    sb.append(pair[1]);
                    i += pair[0].length();
                    continue outer;
                }
            }
            sb.append(s.charAt(i));
            i++;
        }
        return sb.toString();
    }

    public static String slugify(String text, int maxLength) {
        String latin = cyrillicToLatin(fixMixedScript(text == null ? "" : text)).toLowerCase(Locale.ROOT);
        String slug = NON_SLUG.matcher(latin).replaceAll("-");
        slug = slug.replaceAll("(^-+)|(-+$)", "");
        if (slug.length() > maxLength) {
            slug = slug.substring(0, maxLength).replaceAll("-+$", "");
        }
        return slug.isEmpty() ? "proizvod" : slug;
    }

    public static String externalIdOf(String rawName) {
        String id = collapseWhitespace(upper(fixMixedScript(rawName)));
        return id.length() > 450 ? id.substring(0, 450) : id;
    }
}
