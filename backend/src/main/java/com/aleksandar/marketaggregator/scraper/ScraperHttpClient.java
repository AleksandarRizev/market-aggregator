package com.aleksandar.marketaggregator.scraper;

import com.aleksandar.marketaggregator.config.AppProperties;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Connection;
import org.jsoup.HttpStatusException;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

@Slf4j
@Component
public class ScraperHttpClient {

    private final AppProperties.Scraper config;

    public ScraperHttpClient(AppProperties properties) {
        this.config = properties.scraper();
    }

    public Document getDocument(String url) throws IOException {
        return execute(connect(url).method(Connection.Method.GET)).parse();
    }

    public byte[] getBytes(String url) throws IOException {
        return getBytes(url, config.timeoutMs());
    }

    public byte[] getBytes(String url, int timeoutMs) throws IOException {
        return execute(connect(url).timeout(timeoutMs).method(Connection.Method.GET)).bodyAsBytes();
    }

    public String postForText(String url) throws IOException {
        return postForText(url, config.timeoutMs());
    }

    public String postForText(String url, int timeoutMs) throws IOException {
        Connection connection = connect(url)
                .timeout(timeoutMs)
                .method(Connection.Method.POST)
                .header("Content-Type", "application/json; charset=utf-8")
                .header("Accept", "application/json, text/plain, */*")
                .header("X-Requested-With", "XMLHttpRequest")
                .requestBody("{}");
        return execute(connection).body();
    }

    public String postForm(String url, Map<String, String> form) throws IOException {
        Connection connection = connect(url)
                .method(Connection.Method.POST)
                .header("Accept", "application/json, text/javascript, */*; q=0.01")
                .header("X-Requested-With", "XMLHttpRequest")
                .data(form);
        return execute(connection).body();
    }

    public static String describe(IOException e) {
        if (e instanceof ConnectException || e instanceof SocketTimeoutException) {
            return "серверот не е достапен (" + e.getClass().getSimpleName() + ")";
        }
        if (e instanceof UnknownHostException) {
            return "непознат домен " + e.getMessage();
        }
        return e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
    }

    public static boolean isUnreachable(Throwable e) {
        return e instanceof ConnectException || e instanceof UnknownHostException
                || e instanceof SocketTimeoutException && String.valueOf(e.getMessage()).contains("connect");
    }

    public void politeDelay() {
        int min = Math.max(0, config.minDelayMs());
        int max = Math.max(min + 1, config.maxDelayMs());
        try {
            Thread.sleep(ThreadLocalRandom.current().nextInt(min, max + 1));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ScraperException("Scrape interrupted", e);
        }
    }

    private Connection connect(String url) {
        return Jsoup.connect(url)
                .userAgent(config.userAgent())
                .header("Accept-Language", "mk-MK,mk;q=0.9,en;q=0.8")
                .timeout(config.timeoutMs())
                .maxBodySize(0)
                .ignoreContentType(true)
                .followRedirects(true);
    }

    private Connection.Response execute(Connection connection) throws IOException {
        int attempts = Math.max(1, config.retries() + 1);
        IOException last = null;
        for (int attempt = 1; attempt <= attempts; attempt++) {
            try {
                Connection.Response response = connection.execute();
                response.bufferUp();
                return response;
            } catch (UncheckedIOException e) {
                last = e.getCause();
            } catch (HttpStatusException e) {
                if (e.getStatusCode() == 404 || e.getStatusCode() == 403) {
                    throw e;
                }
                last = e;
            } catch (IOException e) {
                if (isUnreachable(e)) {
                    throw e;
                }
                last = e;
            }
            if (attempt < attempts) {
                log.warn("Request to {} failed (attempt {}/{}): {}", connection.request().url(), attempt, attempts,
                        last.getMessage());
                sleepQuietly(1000L * attempt);
            }
        }
        throw last;
    }

    private static void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
