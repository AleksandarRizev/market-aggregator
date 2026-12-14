package com.aleksandar.marketaggregator.util;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

public final class ProductNames {

    private static final Set<String> CONNECTORS = Set.of("СО", "ЗА", "И", "ВО", "ОД", "НА", "ПО", "БЕЗ", "ИЛИ", "СОС");

    private static final Set<String> UNIT_WORDS = Set.of("ГР", "Г", "КГ", "МЛ", "Л", "ЛТ", "ЦЛ", "ДЛ", "КОМ", "БР",
            "ПАРЧЕ", "ПАРЧИЊА", "GR", "G", "KG", "ML", "L", "LT", "CL", "PCS");

    private static final Set<String> MATCH_STOPWORDS = Set.of("СО", "ЗА", "И", "ВО", "ОД", "НА", "ПО", "ИЛИ",
            "SO", "ZA", "I", "VO", "OD", "NA", "PO", "ILI", "ПАК", "ПАКУВАЊЕ", "PAK", "PAKUVANJE");

    private static final Pattern TOKEN_SPLIT = Pattern.compile("[^\\p{L}\\p{N}.%]+");
    private static final Pattern DECIMAL_COMMA = Pattern.compile("(\\d),(\\d)");

    private ProductNames() {
    }

    public static String prettify(String rawName) {
        String text = TextNormalizer.collapseWhitespace(TextNormalizer.fixMixedScript(rawName));
        if (text == null || text.isEmpty()) {
            return text;
        }
        String[] tokens = text.split(" ");
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < tokens.length; i++) {
            if (i > 0) {
                sb.append(' ');
            }
            sb.append(formatToken(tokens[i], i == 0));
        }
        return sb.toString();
    }

    private static String formatToken(String token, boolean first) {
        String upper = TextNormalizer.upper(token);
        String bare = upper.replaceAll("[^\\p{L}]", "");
        if (token.chars().anyMatch(Character::isDigit)) {
            return TextNormalizer.lower(token);
        }
        if (!first && (CONNECTORS.contains(upper) || UNIT_WORDS.contains(bare) && bare.equals(upper.replace(".", "")))) {
            return TextNormalizer.lower(token);
        }
        boolean latinOnly = !bare.isEmpty() && bare.chars().allMatch(c -> c < 0x0250);
        if (latinOnly && bare.length() <= 3) {
            return upper;
        }
        return capitalizeParts(token);
    }

    private static String capitalizeParts(String token) {
        StringBuilder sb = new StringBuilder(token.length());
        boolean startOfPart = true;
        for (int i = 0; i < token.length(); i++) {
            char c = token.charAt(i);
            if (Character.isLetter(c)) {
                sb.append(startOfPart ? Character.toUpperCase(c) : Character.toLowerCase(c));
                startOfPart = false;
            } else {
                sb.append(c);
                startOfPart = c == '-' || c == '/' || c == '(' || c == '"';
            }
        }
        return sb.toString();
    }

    public static String matchKey(String rawName, Quantity quantity) {
        if (rawName == null) {
            return null;
        }
        String text = TextNormalizer.upper(TextNormalizer.fixMixedScript(rawName));
        text = QuantityParser.strip(text);
        text = DECIMAL_COMMA.matcher(text).replaceAll("$1.$2");

        Set<String> tokens = new TreeSet<>();
        for (String raw : TOKEN_SPLIT.split(text)) {
            String token = raw.replaceAll("^\\.+|\\.+$", "");
            if (token.isEmpty() || MATCH_STOPWORDS.contains(token)) {
                continue;
            }
            tokens.add(TextNormalizer.cyrillicToLatin(token));
        }
        if (tokens.isEmpty() || (quantity == null && tokens.size() < 2)) {
            return null;
        }
        String key = String.join(" ", tokens) + (quantity != null ? "|" + quantity.key() : "");
        return key.length() > 450 ? key.substring(0, 450) : key;
    }

    public static String brandFromDescription(String description) {
        if (description == null || description.isBlank()) {
            return null;
        }
        List<String> brandWords = new ArrayList<>();
        for (String word : TextNormalizer.collapseWhitespace(description).split(" ")) {
            String letters = word.replaceAll("[^\\p{L}]", "");
            boolean latinUpper = !letters.isEmpty() && letters.chars().allMatch(c -> c >= 'A' && c <= 'Z');
            if (!latinUpper) {
                break;
            }
            brandWords.add(word);
            if (brandWords.size() == 2) {
                break;
            }
        }
        if (brandWords.isEmpty()) {
            return null;
        }
        String brand = String.join(" ", brandWords).replaceAll("[^\\p{L}\\p{N}&' -]", "").trim();
        if (brand.length() < 2) {
            return null;
        }
        return brand.substring(0, 1) + brand.substring(1).toLowerCase(Locale.ROOT);
    }
}
