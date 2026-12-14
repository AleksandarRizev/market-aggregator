package com.aleksandar.marketaggregator.scraper;

import com.aleksandar.marketaggregator.config.AppProperties;
import com.aleksandar.marketaggregator.util.ProductNames;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

@Slf4j
@Component
public class KamScraper extends AbstractMarketScraper {

    private static final int SLOW_TIMEOUT_MS = 120_000;

    private final AppProperties.Scraper.Kam config;
    private final JsonMapper jsonMapper;
    private final KamPdfParser pdfParser;

    public KamScraper(ScraperHttpClient http, AppProperties properties, JsonMapper jsonMapper, KamPdfParser pdfParser) {
        super(http);
        this.config = properties.scraper().kam();
        this.jsonMapper = jsonMapper;
        this.pdfParser = pdfParser;
    }

    @Override
    public String getMarketSlug() {
        return "kam";
    }

    @Override
    public List<ScrapedProduct> scrapeAll() {
        String pdfUrl = findPriceListUrl();
        http.politeDelay();
        byte[] pdf;
        try {
            pdf = http.getBytes(pdfUrl, SLOW_TIMEOUT_MS);
        } catch (IOException e) {
            throw new ScraperException("Kam: cannot download " + pdfUrl + " (" + ScraperHttpClient.describe(e) + ")", e);
        }
        log.info("Kam: downloaded {} ({} KB)", pdfUrl, pdf.length / 1024);

        List<KamPdfParser.Row> rows = pdfParser.parse(pdf);
        List<ScrapedProduct> products = rows.stream()
                .map(r -> toProduct(r.name(), r.price(), r.unitPrice(), r.description(), r.availability(),
                        r.regularPrice(), r.discount(), r.promoType(), r.promoPeriod(),
                        ProductNames.brandFromDescription(r.description())))
                .filter(Objects::nonNull)
                .toList();
        if (products.isEmpty()) {
            throw new ScraperException("Kam: no products found in " + pdfUrl);
        }
        return products;
    }

    private String findPriceListUrl() {
        String url = config.baseUrl() + "ShopsWeb/LoadShopList";
        KamShop[] shops;
        try {
            shops = jsonMapper.readValue(http.postForText(url, SLOW_TIMEOUT_MS), KamShop[].class);
        } catch (IOException e) {
            throw new ScraperException("Kam: cannot load store list (" + ScraperHttpClient.describe(e) + ")", e);
        } catch (RuntimeException e) {
            throw new ScraperException("Kam: unexpected store list format (" + e.getMessage() + ")", e);
        }
        KamShop shop = Arrays.stream(shops)
                .filter(s -> s.id() == config.shopId())
                .findFirst()
                .orElseThrow(() -> new ScraperException("Kam: store " + config.shopId() + " not found"));
        if (shop.files() == null || shop.files().isEmpty() || shop.files().getFirst().relativePath() == null) {
            throw new ScraperException("Kam: store " + shop.name() + " has no published price list");
        }
        String path = shop.files().getFirst().relativePath();
        return config.baseUrl() + (path.startsWith("/") ? path.substring(1) : path);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record KamShop(@JsonProperty("Id") int id,
                   @JsonProperty("Name") String name,
                   @JsonProperty("ShopFiles") List<KamShopFile> files) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record KamShopFile(@JsonProperty("RelativePath") String relativePath) {
    }
}
