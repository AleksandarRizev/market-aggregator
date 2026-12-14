package com.aleksandar.marketaggregator.util;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SearchText {

    private static final Pattern TOKEN = Pattern.compile("\\p{L}+|\\d+");

    private SearchText() {
    }

    public static String key(String name) {
        return name == null ? null : String.join(" ", tokens(name));
    }

    public static List<String> tokens(String text) {
        List<String> tokens = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return tokens;
        }
        String upper = TextNormalizer.upper(TextNormalizer.fixMixedScript(text));
        Matcher m = TOKEN.matcher(upper);
        while (m.find()) {
            String token = m.group();
            tokens.add(Character.isDigit(token.charAt(0)) ? token : MatchText.fold(token));
        }
        return tokens;
    }
}
