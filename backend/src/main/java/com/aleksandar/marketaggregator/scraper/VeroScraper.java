package com.aleksandar.marketaggregator.scraper;

import com.aleksandar.marketaggregator.config.AppProperties;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.HttpStatusException;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
public class VeroScraper extends AbstractMarketScraper {

    private final AppProperties.Scraper.Vero config;

    public VeroScraper(ScraperHttpClient http, AppProperties properties) {
        super(http);
        this.config = properties.scraper().vero();
    }

    @Override
    public String getMarketSlug() {
        return "vero";
    }

    @Override
    public List<ScrapedProduct> scrapeAll() {
        List<ScrapedProduct> products = new ArrayList<>();
        for (int page = 1; page <= config.maxPages(); page++) {
            String url = config.baseUrl() + config.storeCode() + "_" + page + ".html";
            Document doc;
            try {
                doc = http.getDocument(url);
            } catch (HttpStatusException e) {
                if (e.getStatusCode() == 404 && page > 1) {
                    break;
                }
                throw new ScraperException("Vero: HTTP " + e.getStatusCode() + " for " + url, e);
            } catch (IOException e) {
                throw new ScraperException("Vero: cannot download " + url + " (" + ScraperHttpClient.describe(e) + ")", e);
            }

            List<ScrapedProduct> pageProducts = parsePage(doc);
            log.debug("Vero page {}: {} products", page, pageProducts.size());
            if (pageProducts.isEmpty()) {
                break;
            }
            products.addAll(pageProducts);

            String nextPage = config.storeCode() + "_" + (page + 1) + ".html";
            if (doc.selectFirst("a[href=" + nextPage + "]") == null) {
                break;
            }
            http.politeDelay();
        }
        if (products.isEmpty()) {
            throw new ScraperException("Vero: no products found in the price list");
        }
        return products;
    }

    List<ScrapedProduct> parsePage(Document doc) {
        Element table = null;
        for (Element candidate : doc.select("table")) {
            if (candidate.selectFirst("th") != null) {
                table = candidate;
                break;
            }
        }
        List<ScrapedProduct> result = new ArrayList<>();
        if (table == null) {
            return result;
        }
        for (Element row : table.select("tr")) {
            Elements cells = row.select("> td");
            if (cells.size() < 5) {
                continue;
            }
            ScrapedProduct product = toProduct(
                    cells.get(0).text(),
                    cells.get(1).text(),
                    cells.get(2).text(),
                    cells.get(4).text(),
                    cells.get(3).text(),
                    cell(cells, 5),
                    cell(cells, 7),
                    cell(cells, 8),
                    cell(cells, 9),
                    null);
            if (product != null) {
                result.add(product);
            }
        }
        return result;
    }

    private static String cell(Elements cells, int index) {
        return index < cells.size() ? cells.get(index).text() : null;
    }
}
