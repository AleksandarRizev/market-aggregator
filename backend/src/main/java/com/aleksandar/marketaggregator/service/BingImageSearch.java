package com.aleksandar.marketaggregator.service;

import com.aleksandar.marketaggregator.config.AppProperties;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Connection;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Component
public class BingImageSearch {

    private static final String SEARCH_URL = "https://www.bing.com/images/search?first=1&count=10&qft=+filterui:photo-photo&q=";
    private static final Pattern MURL = Pattern.compile("\"murl\"\\s*:\\s*\"(.*?)\"");
    private static final Pattern TURL = Pattern.compile("\"turl\"\\s*:\\s*\"(.*?)\"");
    private static final int MAX_URL_LENGTH = 1000;

    public record SearchResult(Optional<String> imageUrl, boolean blocked) {
    }

    private final String userAgent;
    private final int timeoutMs;

    public BingImageSearch(AppProperties properties) {
        this.userAgent = properties.scraper().userAgent();
        this.timeoutMs = Math.min(20_000, properties.scraper().timeoutMs());
    }

    public SearchResult firstImage(String query) throws IOException {
        Document doc = Jsoup.connect(SEARCH_URL + URLEncoder.encode(query, StandardCharsets.UTF_8))
                .userAgent(userAgent)
                .header("Accept-Language", "mk-MK,mk;q=0.9,en;q=0.8")
                .timeout(timeoutMs)
                .maxBodySize(0)
                .get();
        List<String[]> candidates = new ArrayList<>();
        for (Element link : doc.select("a.iusc[m]")) {
            String json = link.attr("m");
            String original = extract(MURL, json);
            String thumbnail = extract(TURL, json);
            if (original != null || thumbnail != null) {
                candidates.add(new String[]{original, thumbnail});
            }
            if (candidates.size() >= 3) {
                break;
            }
        }
        if (candidates.isEmpty()) {
            boolean blocked = doc.selectFirst("#sb_form_q, input[name=q]") == null;
            return new SearchResult(Optional.empty(), blocked);
        }
        for (String[] candidate : candidates) {
            if (isUsable(candidate[0]) && answersWithImage(candidate[0])) {
                return new SearchResult(Optional.of(candidate[0]), false);
            }
            if (isUsable(candidate[1])) {
                return new SearchResult(Optional.of(candidate[1]), false);
            }
        }
        return new SearchResult(Optional.empty(), false);
    }

    private static String extract(Pattern pattern, String json) {
        Matcher m = pattern.matcher(json);
        if (!m.find()) {
            return null;
        }
        return m.group(1).replace("\\/", "/").replace("\\u0026", "&").replace("&amp;", "&");
    }

    private static boolean isUsable(String url) {
        if (url == null || url.length() > MAX_URL_LENGTH || !url.matches("(?i)^https?://.+")) {
            return false;
        }
        String lower = url.toLowerCase();
        return !lower.contains(".svg") && !lower.contains("pazarluk.mk");
    }

    private boolean answersWithImage(String url) {
        try {
            Connection.Response response = Jsoup.connect(url)
                    .userAgent(userAgent)
                    .timeout(8000)
                    .ignoreContentType(true)
                    .ignoreHttpErrors(true)
                    .maxBodySize(2048)
                    .followRedirects(true)
                    .execute();
            String type = response.contentType();
            return response.statusCode() == 200 && type != null && type.toLowerCase().startsWith("image/");
        } catch (IOException | IllegalArgumentException e) {
            return false;
        }
    }
}
