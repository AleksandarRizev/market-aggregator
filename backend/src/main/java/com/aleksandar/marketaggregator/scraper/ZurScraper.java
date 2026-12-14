package com.aleksandar.marketaggregator.scraper;

import com.aleksandar.marketaggregator.config.AppProperties;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class ZurScraper extends AbstractMarketScraper {

    private final AppProperties.Scraper.Zur config;
    private final JsonMapper jsonMapper;

    public ZurScraper(ScraperHttpClient http, AppProperties properties, JsonMapper jsonMapper) {
        super(http);
        this.config = properties.scraper().zur();
        this.jsonMapper = jsonMapper;
    }

    @Override
    public String getMarketSlug() {
        return "zur";
    }

    @Override
    public List<ScrapedProduct> scrapeAll() {
        String url = config.baseUrl() + "wp-admin/admin-ajax.php";
        List<ScrapedProduct> products = new ArrayList<>();
        int totalPages = 1;
        for (int page = 1; page <= Math.min(totalPages, config.maxPages()); page++) {
            ZurResponse response;
            try {
                String body = http.postForm(url, Map.of(
                        "action", "load_prices_data",
                        "org", String.valueOf(config.org()),
                        "page", String.valueOf(page),
                        "search", "",
                        "limit", String.valueOf(config.pageSize())));
                response = jsonMapper.readValue(body, ZurResponse.class);
            } catch (IOException e) {
                throw new ScraperException("Zur: cannot download page " + page + " (" + ScraperHttpClient.describe(e) + ")", e);
            } catch (RuntimeException e) {
                throw new ScraperException("Zur: unexpected response on page " + page + " (" + e.getMessage() + ")", e);
            }
            if (!response.success() || response.data() == null) {
                throw new ScraperException("Zur: the price list returned an error for store " + config.org());
            }
            totalPages = Math.max(1, response.data().totalPages());
            List<ScrapedProduct> pageProducts = parseRows(response.data().html());
            log.debug("Zur page {}/{}: {} products", page, totalPages, pageProducts.size());
            if (pageProducts.isEmpty()) {
                break;
            }
            products.addAll(pageProducts);
            if (page < totalPages) {
                http.politeDelay();
            }
        }
        if (products.isEmpty()) {
            throw new ScraperException("Zur: no products found for store " + config.org());
        }
        long unique = products.stream().map(ScrapedProduct::externalId).distinct().count();
        if (unique < products.size()) {
            log.warn("Zur: {} duplicate rows across pages - the paging order is unstable and some items were missed; "
                    + "increase app.scraper.zur.page-size", products.size() - unique);
        }
        return products;
    }

    List<ScrapedProduct> parseRows(String rowsHtml) {
        List<ScrapedProduct> result = new ArrayList<>();
        if (rowsHtml == null || rowsHtml.isBlank()) {
            return result;
        }
        Element table = Jsoup.parseBodyFragment("<table><tbody>" + rowsHtml + "</tbody></table>").selectFirst("table");
        if (table == null) {
            return result;
        }
        for (Element row : table.select("tr")) {
            Elements cells = row.select("> td");
            if (cells.size() < 6) {
                continue;
            }
            String code = cells.get(0).text().trim();
            String description = cells.get(4).text().trim();
            ScrapedProduct product = toProduct(
                    cells.get(1).text(),
                    cells.get(2).text(),
                    cells.get(3).text(),
                    description.equals("/") ? null : description,
                    cells.get(5).text(),
                    cell(cells, 6),
                    cell(cells, 7),
                    cell(cells, 8),
                    cell(cells, 9),
                    null);
            if (product != null) {
                result.add(code.isEmpty() ? product : product.toBuilder().externalId("ZUR-" + code).build());
            }
        }
        return result;
    }

    private static String cell(Elements cells, int index) {
        return index < cells.size() ? cells.get(index).text() : null;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ZurResponse(boolean success, ZurData data) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ZurData(String html, @JsonProperty("total_pages") int totalPages) {
    }
}
