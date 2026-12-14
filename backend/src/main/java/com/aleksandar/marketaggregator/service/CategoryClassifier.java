package com.aleksandar.marketaggregator.service;

import com.aleksandar.marketaggregator.util.MatchText;
import com.aleksandar.marketaggregator.util.TextNormalizer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

@Slf4j
@Component
public class CategoryClassifier {

    public static final String FALLBACK_SLUG = "ostanato";
    private static final String RULES_FILE = "category-rules.txt";
    private static final Pattern WORD_SPLIT = Pattern.compile("[^\\p{L}\\p{N}]+");

    private record Keyword(String slug, String[] tokens, boolean[] prefix, boolean weak, int order) {

        boolean matchesAt(List<String> words, int start) {
            if (start + tokens.length > words.size()) {
                return false;
            }
            for (int j = 0; j < tokens.length; j++) {
                String word = words.get(start + j);
                if (word.isEmpty()) {
                    return false;
                }
                boolean ok = prefix[j] ? word.startsWith(tokens[j]) : word.equals(tokens[j]);
                if (!ok) {
                    return false;
                }
            }
            return true;
        }

        int weight() {
            return tokens.length * 1000 + String.join(" ", tokens).length();
        }
    }

    private final Map<String, List<Keyword>> exactIndex = new HashMap<>();
    private final Map<String, List<Keyword>> prefixIndex = new HashMap<>();
    private final List<String[]> ignoredPhrases = new ArrayList<>();
    private final Set<String> slugs = new LinkedHashSet<>();
    private final Set<String> typeWords = new java.util.HashSet<>();
    private final List<String> typeStems = new ArrayList<>();
    private final Set<String> flavourWords = new java.util.HashSet<>();
    private final List<String> flavourStems = new ArrayList<>();
    private static final Set<String> FLAVOUR_RULES =
            Set.of("svezho-ovoshje", "svezh-zelenchuk", "suvo-ovoshje-jatki");

    public CategoryClassifier() {
        load();
    }

    public Set<String> getSlugs() {
        return Collections.unmodifiableSet(slugs);
    }

    public boolean isTypeWord(String foldedToken) {
        return matches(foldedToken, typeWords, typeStems);
    }

    public boolean isFlavourWord(String foldedToken) {
        return matches(foldedToken, flavourWords, flavourStems);
    }

    private static boolean matches(String token, Set<String> words, List<String> stems) {
        if (words.contains(token)) {
            return true;
        }
        for (String stem : stems) {
            if (token.startsWith(stem)) {
                return true;
            }
        }
        return false;
    }

    public String classify(String rawCategory, String name) {
        List<List<String>> categoryParts = new ArrayList<>();
        if (rawCategory != null && !rawCategory.isBlank()) {
            String[] parts = rawCategory.split("\\s*-\\s*");
            for (int i = parts.length - 1; i >= 0; i--) {
                categoryParts.add(tokenize(parts[i]));
            }
        }
        List<String> nameWords = tokenize(name);

        for (boolean weak : new boolean[]{false, true}) {
            for (List<String> words : categoryParts) {
                String slug = bestMatch(words, weak);
                if (slug != null) {
                    return slug;
                }
            }
            String slug = bestMatch(nameWords, weak);
            if (slug != null) {
                return slug;
            }
        }
        return FALLBACK_SLUG;
    }

    private String bestMatch(List<String> words, boolean weak) {
        Keyword best = null;
        for (int i = 0; i < words.size(); i++) {
            String word = words.get(i);
            if (word.isEmpty()) {
                continue;
            }
            for (Keyword keyword : candidates(word)) {
                if (keyword.weak() != weak || !keyword.matchesAt(words, i)) {
                    continue;
                }
                if (best == null
                        || keyword.weight() > best.weight()
                        || keyword.weight() == best.weight() && keyword.order() < best.order()) {
                    best = keyword;
                }
            }
            if (best != null) {
                return best.slug();
            }
        }
        return null;
    }

    private List<Keyword> candidates(String word) {
        List<Keyword> result = new ArrayList<>(exactIndex.getOrDefault(word, List.of()));
        for (int length = 1; length <= word.length(); length++) {
            List<Keyword> byPrefix = prefixIndex.get(word.substring(0, length));
            if (byPrefix != null) {
                result.addAll(byPrefix);
            }
        }
        return result;
    }

    private List<String> tokenize(String text) {
        List<String> words = new ArrayList<>();
        if (text == null) {
            return words;
        }
        for (String word : WORD_SPLIT.split(TextNormalizer.upper(TextNormalizer.fixMixedScript(text)))) {
            if (!word.isEmpty()) {
                words.add(word);
            }
        }
        for (String[] phrase : ignoredPhrases) {
            for (int i = 0; i + phrase.length <= words.size(); i++) {
                boolean match = true;
                for (int j = 0; j < phrase.length; j++) {
                    if (!words.get(i + j).equals(phrase[j])) {
                        match = false;
                        break;
                    }
                }
                if (match) {
                    for (int j = 0; j < phrase.length; j++) {
                        words.set(i + j, "");
                    }
                }
            }
        }
        return words;
    }

    private void load() {
        ClassPathResource resource = new ClassPathResource(RULES_FILE);
        int order = 0;
        int keywords = 0;
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.strip();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                int colon = line.indexOf(':');
                if (colon <= 0) {
                    log.warn("Ignoring malformed category rule line: {}", line);
                    continue;
                }
                String slug = line.substring(0, colon).strip();
                for (String raw : line.substring(colon + 1).split(",")) {
                    String entry = raw.strip();
                    if (entry.isEmpty()) {
                        continue;
                    }
                    if (slug.equals("ignore")) {
                        ignoredPhrases.add(TextNormalizer.upper(entry).split("\\s+"));
                        continue;
                    }
                    addKeyword(slug, entry, order++);
                    keywords++;
                }
                if (!slug.equals("ignore")) {
                    slugs.add(slug);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot load " + RULES_FILE, e);
        }
        log.info("Loaded {} category keywords for {} subcategories", keywords, slugs.size());
    }

    private void addKeyword(String slug, String entry, int order) {
        boolean weak = entry.startsWith("~");
        String phrase = TextNormalizer.upper(weak ? entry.substring(1) : entry);
        List<String> tokenList = new ArrayList<>();
        List<Boolean> prefixList = new ArrayList<>();
        for (String part : phrase.split("\\s+")) {
            boolean isPrefix = part.endsWith("*");
            String[] words = WORD_SPLIT.split(isPrefix ? part.substring(0, part.length() - 1) : part);
            for (int i = 0; i < words.length; i++) {
                if (!words[i].isEmpty()) {
                    tokenList.add(words[i]);
                    prefixList.add(isPrefix && i == words.length - 1);
                }
            }
        }
        if (tokenList.isEmpty()) {
            return;
        }
        String[] tokens = tokenList.toArray(String[]::new);
        boolean[] prefix = new boolean[tokens.length];
        for (int i = 0; i < prefix.length; i++) {
            prefix[i] = prefixList.get(i);
        }
        if (tokens.length == 1) {
            String folded = MatchText.fold(tokens[0]);
            Set<String> words = weak ? (FLAVOUR_RULES.contains(slug) ? flavourWords : null) : typeWords;
            List<String> stems = weak ? (FLAVOUR_RULES.contains(slug) ? flavourStems : null) : typeStems;
            if (words != null && !prefix[0]) {
                words.add(folded);
            } else if (stems != null && folded.length() >= 4) {
                stems.add(folded);
            }
        }
        Keyword keyword = new Keyword(slug, tokens, prefix, weak, order);
        Map<String, List<Keyword>> index = prefix[0] ? prefixIndex : exactIndex;
        index.computeIfAbsent(tokens[0], k -> new ArrayList<>()).add(keyword);
    }
}
