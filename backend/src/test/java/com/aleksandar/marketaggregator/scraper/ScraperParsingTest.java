package com.aleksandar.marketaggregator.scraper;

import com.aleksandar.marketaggregator.TestProperties;
import com.aleksandar.marketaggregator.config.AppProperties;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ScraperParsingTest {

    private static final AppProperties PROPERTIES = TestProperties.create();
    private static final ScraperHttpClient HTTP = new ScraperHttpClient(PROPERTIES);

    private static Document html(String name) throws IOException {
        try (InputStream in = ScraperParsingTest.class.getResourceAsStream("/fixtures/" + name)) {
            return Jsoup.parse(in, StandardCharsets.UTF_8.name(), "http://localhost/");
        }
    }

    private static byte[] bytes(String name) throws IOException {
        try (InputStream in = ScraperParsingTest.class.getResourceAsStream("/fixtures/" + name)) {
            return in.readAllBytes();
        }
    }

    @Test
    void parsesVeroPriceList() throws IOException {
        List<ScrapedProduct> products = new VeroScraper(HTTP, PROPERTIES).parsePage(html("vero-97_1.html"));

        assertThat(products).hasSizeGreaterThan(20);
        ScrapedProduct first = products.getFirst();
        assertThat(first.name()).isEqualTo("СЕТ УЗО МИНИ 0.7Л СО 1 ЧАША");
        assertThat(first.price()).isEqualByComparingTo("559");
        assertThat(first.regularPrice()).isEqualByComparingTo("659");
        assertThat(first.discountPercent()).isEqualTo(15);
        assertThat(first.promoEndsOn()).isEqualTo(LocalDate.of(2026, 9, 30));
        assertThat(first.rawCategory()).isEqualTo("АЛКОХОЛНИ ПИЈАЛОЦИ - АПЕРИТИВИ");
        assertThat(first.unit()).isEqualTo("700 мл");
        assertThat(first.available()).isTrue();
    }

    @Test
    void parsesRamstorePriceList() throws IOException {
        List<ScrapedProduct> products = new RamstoreScraper(HTTP, PROPERTIES).parse(html("ramstore-ohrid.html"));

        assertThat(products).hasSize(20);
        ScrapedProduct first = products.getFirst();
        assertThat(first.name()).isEqualTo("СОНЧЕВА ДОЛИНА ОРИЗ 900 ГР");
        assertThat(first.price()).isEqualByComparingTo("145");
        assertThat(first.regularPrice()).isNull();
        assertThat(first.rawCategory()).isEqualTo("ОРИЗ");

        ScrapedProduct promo = products.stream()
                .filter(p -> p.name().equals("СОНЧЕВА ДОЛИНА ОРИЗ КРУПЕН 900ГР"))
                .findFirst().orElseThrow();
        assertThat(promo.price()).isEqualByComparingTo("119");
        assertThat(promo.regularPrice()).isEqualByComparingTo("149");
        assertThat(promo.discountPercent()).isEqualTo(20);
        assertThat(promo.promoLabel()).isEqualTo("АКЦИСКА ПРОДАЖБА");
    }

    @Test
    void parsesZurAjaxPriceList() throws IOException {
        JsonMapper json = JsonMapper.builder().build();
        ZurScraper scraper = new ZurScraper(HTTP, PROPERTIES, json);
        ZurScraper.ZurResponse response = json.readValue(bytes("zur-org43-page1.json"), ZurScraper.ZurResponse.class);
        List<ScrapedProduct> products = scraper.parseRows(response.data().html());

        assertThat(products).hasSize(20);
        ScrapedProduct first = products.getFirst();
        assertThat(first.externalId()).isEqualTo("ZUR-051726");
        assertThat(first.name()).isEqualTo("БУ ДЕО ВАЈБ 150МЛ");
        assertThat(first.price()).isEqualByComparingTo("145");
        assertThat(first.regularPrice()).isEqualByComparingTo("239");
        assertThat(first.discountPercent()).isEqualTo(39);
        assertThat(first.promoLabel()).isEqualTo("Промоција");
        assertThat(first.promoEndsOn()).isEqualTo(LocalDate.of(2026, 10, 31));
        assertThat(first.unit()).isEqualTo("150 мл");
        assertThat(first.rawCategory()).isNull();

        ScrapedProduct regular = products.getLast();
        assertThat(regular.regularPrice()).isNull();
        assertThat(regular.discountPercent()).isNull();
    }

    @Test
    void reconstructsKamPdfTable() throws IOException {
        List<KamPdfParser.Row> rows = new KamPdfParser().parse(bytes("kam-pricelist-sample.pdf"));

        assertThat(rows).hasSizeGreaterThan(15);
        KamPdfParser.Row first = rows.getFirst();
        assertThat(first.name()).isEqualTo("БОНБОНИ ЕВРОПА НОИР 100ГР");
        assertThat(first.price()).isEqualTo("24ден.");
        assertThat(first.availability()).isEqualTo("Да");

        KamPdfParser.Row promo = rows.get(1);
        assertThat(promo.name()).isEqualTo("ТОРТ. ДОРА КАКАО ФИЛ280");
        assertThat(promo.price()).isEqualTo("75ден.");
        assertThat(promo.regularPrice()).isEqualTo("89ден.");
        assertThat(promo.discount()).contains("16%");
        assertThat(promo.promoPeriod()).isEqualTo("21.09.2026 до 27.09.2026");
        assertThat(promo.description()).startsWith("MIDI ТОРТИЧКИ");
    }
}
