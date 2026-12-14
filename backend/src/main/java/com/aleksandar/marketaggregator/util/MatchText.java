package com.aleksandar.marketaggregator.util;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MatchText {

    public record Signature(Set<String> tokens, Set<String> abbreviations, Set<String> numbers, String quantityKey) {

        public boolean isAbbreviation(String token) {
            return abbreviations.contains(token);
        }
    }

    private static final Pattern TOKEN = Pattern.compile("(\\p{L}+)(\\.)?|(\\d+(?:\\.\\d+)?%?)");
    private static final Pattern DECIMAL_COMMA = Pattern.compile("(\\d),(\\d)");

    private static final Set<String> STOPWORDS = Set.of(
            "СО", "ЗА", "И", "ВО", "ОД", "НА", "ПО", "ИЛИ", "БЕЗ", "СОС",
            "SO", "ZA", "I", "VO", "OD", "NA", "PO", "ILI", "WITH", "AND", "THE",
            "ПАК", "ПАКУВАЊЕ", "ПАКЕТ", "КЕСА", "ШИШЕ", "ЛИМЕНКА", "ТЕГЛА", "ПЕТ", "КУТИЈА",
            "ГРАТИС", "АКЦИЈА", "ПРОМО", "НОВО", "ПОДАРОК", "БР", "КОМ", "ПАРЧЕ", "ПАРЧИЊА", "ПАР", "ДЕН");

    private static final Map<String, String> NUMBER_WORDS = Map.of(
            "ЕДЕН", "1", "ЕДНА", "1", "ЕДНО", "1",
            "ДВА", "2", "ДВЕ", "2", "ТРИ", "3", "ЧЕТИРИ", "4");

    private MatchText() {
    }

    public static Signature signature(String rawName, Quantity quantity) {
        Set<String> tokens = new LinkedHashSet<>();
        Set<String> abbreviations = new LinkedHashSet<>();
        Set<String> numbers = new LinkedHashSet<>();
        if (rawName == null) {
            return new Signature(tokens, abbreviations, numbers, quantity == null ? null : quantity.key());
        }
        String text = TextNormalizer.upper(TextNormalizer.fixMixedScript(rawName));
        text = QuantityParser.strip(text);
        text = DECIMAL_COMMA.matcher(text).replaceAll("$1.$2");
        String quantityAmount = quantity == null ? null : quantity.amount().stripTrailingZeros().toPlainString();

        Matcher m = TOKEN.matcher(text);
        while (m.find()) {
            if (m.group(1) != null) {
                String word = m.group(1);
                String spelledNumber = NUMBER_WORDS.get(word);
                if (spelledNumber != null) {
                    if (!spelledNumber.equals(quantityAmount) && !isPackageNumber(spelledNumber, quantity)) {
                        numbers.add(spelledNumber);
                    }
                    continue;
                }
                if (word.length() < 2 || STOPWORDS.contains(word)) {
                    continue;
                }
                String folded = fold(word);
                if (folded.length() < 2) {
                    continue;
                }
                tokens.add(folded);
                if (m.group(2) != null && word.length() <= 8) {
                    abbreviations.add(folded);
                }
            } else {
                String number = m.group(3);
                if (number.equals(quantityAmount) || isPackageNumber(number, quantity)) {
                    continue;
                }
                numbers.add(number);
            }
        }
        return new Signature(Collections.unmodifiableSet(tokens), Collections.unmodifiableSet(abbreviations),
                Collections.unmodifiableSet(numbers), quantity == null ? null : quantity.key());
    }

    private static boolean isPackageNumber(String number, Quantity quantity) {
        if (quantity == null || number.endsWith("%")) {
            return false;
        }
        try {
            BigDecimal value = new BigDecimal(number);
            BigDecimal amount = quantity.amount();
            return value.multiply(BigDecimal.valueOf(1000)).compareTo(amount) == 0 || value.compareTo(amount) == 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public static String fold(String word) {
        String s = TextNormalizer.cyrillicToLatin(word);
        s = s.replace("PH", "F").replace("TH", "T").replace("CK", "K")
                .replace('C', 'K').replace('Q', 'K').replace('W', 'V').replace('Y', 'I')
                .replace("X", "KS");
        StringBuilder sb = new StringBuilder(s.length());
        char previous = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c != previous || !Character.isLetter(c)) {
                sb.append(c);
            }
            previous = c;
        }
        return sb.toString();
    }
}
