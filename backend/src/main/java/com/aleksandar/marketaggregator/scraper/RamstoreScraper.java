package com.aleksandar.marketaggregator.scraper;

import com.aleksandar.marketaggregator.config.AppProperties;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Component
public class RamstoreScraper extends AbstractMarketScraper {

    private final AppProperties.Scraper.Ramstore config;

    public RamstoreScraper(ScraperHttpClient http, AppProperties properties) {
        super(http);
        this.config = properties.scraper().ramstore();
    }

    @Override
    public String getMarketSlug() {
        return "ramstore";
    }

    @Override
    public List<ScrapedProduct> scrapeAll() {
        Document doc;
        try {
            doc = http.getDocument(config.url());
        } catch (IOException e) {
            throw new ScraperException("Ramstore: cannot download " + config.url() + " (" + ScraperHttpClient.describe(e) + ")", e);
        }
        List<ScrapedProduct> products = parse(doc);
        if (products.isEmpty()) {
            throw new ScraperException("Ramstore: product table not found or empty");
        }
        return products;
    }

    List<ScrapedProduct> parse(Document doc) {
        List<ScrapedProduct> result = new ArrayList<>();
        Element table = doc.getElementById("productsTable");
        if (table == null) {
            return result;
        }
        for (Element row : table.select("tbody > tr")) {
            Elements cells = row.select("> td");
            if (cells.size() < 5) {
                continue;
            }
            ScrapedProduct product = toProduct(
                    cells.get(0).text(),
                    cells.get(1).text(),
                    cells.get(2).text(),
                    cells.get(3).text(),
                    cells.get(4).text(),
                    cell(cells, 5),
                    cell(cells, 6),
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
