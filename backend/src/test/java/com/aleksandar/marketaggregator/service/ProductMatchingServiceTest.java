package com.aleksandar.marketaggregator.service;

import com.aleksandar.marketaggregator.TestProperties;
import com.aleksandar.marketaggregator.util.MatchText;
import com.aleksandar.marketaggregator.util.QuantityParser;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ProductMatchingServiceTest {

    private static ProductMatchingService matcher;
    private static Map<String, Double> idf;

    @BeforeAll
    static void setUp() {
        matcher = new ProductMatchingService(null, null, null, null, new CategoryClassifier(), null, TestProperties.create());
        idf = new HashMap<>();
        for (String generic : List.of("КРЕМ", "МЛЕКО", "ЈОГУРТ", "ПИЈАЛОК", "СОК", "ШАМПОН", "ГЕЛ", "ДЕТЕРГЕНТ",
                "ОМЕКНУВАЧ", "КАКАО", "ТЕЧЕН", "ЗА", "КОЛАЧИ", "ОРИЗ", "ВИНО", "ЧОКОЛАДО", "КАФЕ", "ИНСТАНТ")) {
            idf.put(MatchText.fold(generic), 2.5);
        }
        idf.put("__max__", 8.0);
    }

    @ParameterizedTest(name = "\"{0}\" = \"{1}\"")
    @CsvSource(delimiter = '|', value = {
            "НУТЕЛА 400 Г                           | КРЕМ НУТЕЛА 400ГР",
            "НУТЕЛА 400 Г                           | NUTELLA 400G",
            "ЛАЗАР ТЕМЈАНИКА ВИНО 0,75Л             | Вино Лазар Темјаника 0.75л",
            "ТОРТИЧКИ ДОРА КАКАО 280Г               | ТОРТ. ДОРА КАКАО 280Г",
            "БОХОР ОМЕКНУВАЧ АЗУР КОНЦЕНТРАТ 1.5Л   | БОХОР ОМЕКНУВАЧ АЗУР КОНЦЕТРАТ 1.5Л",
            "ИНСТАНТ КАФЕ ЈАКОБС МОНАРХ 200Г         | ЈАКОБС МОНАРХ 200ГР",
            "ОРЕО КОЛАЧИ 264 ГР                      | КОЛАЧИ ОРЕО 264ГР"
    })
    void linksTheSameProduct(String a, String b) {
        assertThat(matcher.wouldMatch(a, b, idf)).as("%s ~ %s", a, b).isTrue();
    }

    @ParameterizedTest(name = "\"{0}\" != \"{1}\"")
    @CsvSource(delimiter = '|', value = {
            "ЗБРЕГОВ МЛЕКО 3,2% 1Л            | ЗБРЕГОВ ЈОГУРТ 3,2% 1Л",
            "КОКА КОЛА 0.5Л                   | КОКА КОЛА ВИШНА 0.5Л",
            "ЗБРЕГОВ МЛЕКО 3,2% 1Л            | ЗБРЕГОВ МЛЕКО 2,8% 1Л",
            "НУТЕЛА 400Г                      | НУТЕЛА 750Г",
            "ДАК ТЕЧНОСТ ЗА ВЦ ПАЈН 750МЛ      | ДАК ТЕЧНОСТ ЗА ВЦ МАРИН 750МЛ",
            "ПЕРСИЛ ГЕЛ ЛАВАНДА 2.7Л          | ПЕРСИЛ ГЕЛ РЕГУЛАР 2.7Л",
            "ПЕРСИЛ ГЕЛ 2.7Л                  | АРИЕЛ ГЕЛ 2.7Л",
            "ФИНИШ КВАНТУМ СЕ ВО ЕДНО ЛИМОН 18/1 | ДЕТЕРГЕНТ ФИНИШ ТАБЛЕТИ ЗА САДОВИ КВАНТУМ ЛИМОН СЕ ВО ЕДНО 120/1"
    })
    void keepsDifferentProductsApart(String a, String b) {
        assertThat(matcher.wouldMatch(a, b, idf)).as("%s vs %s", a, b).isFalse();
    }

    @Test
    void prefersTheMostDescriptiveName() {
        assertThat(ProductMatchingService.bestName(List.of("ТОРТ. ДОРА КАКАО ФИЛ280", "ТОРТИЧКИ ДОРА СО КАКАО ФИЛ 280Г")))
                .isEqualTo("ТОРТИЧКИ ДОРА СО КАКАО ФИЛ 280Г");
    }

    private static Object[] offer(long productId, long offerId, long marketId, String name, String unitPrice,
                                  String price, String regular) {
        return new Object[]{productId, marketId, name, unitPrice, new BigDecimal(price), null, null, false, false,
                regular == null ? null : new BigDecimal(regular), offerId};
    }

    @Test
    void splitsAProductWhoseOffersHaveDifferentPackSizes() {
        List<ProductMatchingService.Split> splits = matcher.findInconsistentProducts(List.of(
                offer(193, 1, 2, "ФИНИШ ТАБЛЕТИ КВАНТУМ СЕ ВО ЕДНО 18/1 ЛИМОН", "1 ПАРЧЕ =20.28ДЕН", "365", "489"),
                offer(193, 2, 1, "ДЕТЕРГЕНТ ФИНИШ ТАБЛЕТИ ЗА САДОВИ КВАНТУМ ЛИМОН СЕ ВО ЕДНО 120/1", "12 ден/парче", "1449", null),
                offer(193, 3, 4, "ФИНИШ КВАНТУМ СЕ ВО ЕДНО ЛИМОН 18/1", null, "315", null),
                offer(7, 4, 1, "СОК 1Л", null, "50", "99"),
                offer(7, 5, 2, "СОК 1Л", null, "95", null)));
        assertThat(splits).hasSize(1);
        assertThat(splits.getFirst().removed()).extracting(ProductMatchingService.OfferInfo::offerId).containsExactly(2L);
        assertThat(splits.getFirst().kept()).extracting(ProductMatchingService.OfferInfo::offerId).containsExactlyInAnyOrder(1L, 3L);
    }

    @Test
    void splitsAnOfferWithAnImplausiblePrice() {
        List<ProductMatchingService.Split> splits = matcher.findInconsistentProducts(List.of(
                offer(9, 1, 1, "КАФЕ НЕСКАФЕ 3 ВО 1 СТРОНГ 14ГР", null, "14", "17"),
                offer(9, 2, 2, "КАФЕ НЕСКАФЕ 3 ВО 1 СТРОНГ 14ГР", null, "17", null),
                offer(9, 3, 4, "НЕСКАФЕ 3ВО1 СТРОНГ 14ГР", null, "145", null)));
        assertThat(splits).hasSize(1);
        assertThat(splits.getFirst().removed()).extracting(ProductMatchingService.OfferInfo::offerId).containsExactly(3L);
    }

    @Test
    void splitsAMultipackFromTheSingleItemAtALowerPriceRatio() {
        List<ProductMatchingService.Split> splits = matcher.findInconsistentProducts(List.of(
                offer(11, 1, 1, "САПУН ПАЛМОЛИВ ЦРНА ОРХИДЕЈА 90Г", null, "49", null),
                offer(11, 2, 2, "ПАЛМОЛИВЕ САПУН ЦРНА ОРХИДЕЈА 90 ГР", null, "45", null),
                offer(11, 3, 4, "ПАЛМОЛИВ САПУН ОРХИДЕЈА 90Г 3+1 СЕТ", null, "109", null),
                offer(12, 4, 1, "ЗАЧИН ВЕГЕТА ЧИЛИ И СОЛ 40ГР", null, "176", null),
                offer(12, 5, 4, "ЧИЛИ ЗАЧИН 40ГР. ВЕГЕТА", null, "80", null)));
        assertThat(splits).hasSize(1);
        assertThat(splits.getFirst().productId()).isEqualTo(11L);
        assertThat(splits.getFirst().removed()).extracting(ProductMatchingService.OfferInfo::offerId).containsExactly(3L);
    }

    @Test
    void comparesQuantitiesWithTolerance() {
        assertThat(ProductMatchingService.quantitiesCompatible(
                QuantityParser.parse("СИРЕЊЕ 1КГ").orElseThrow(), QuantityParser.parse("СИРЕЊЕ 960Г").orElseThrow())).isTrue();
        assertThat(ProductMatchingService.quantitiesCompatible(
                QuantityParser.parse("ТАБЛЕТИ 18/1").orElseThrow(), QuantityParser.parse("ТАБЛЕТИ 120/1").orElseThrow())).isFalse();
        assertThat(ProductMatchingService.priceRatio(new BigDecimal("100"), new BigDecimal("250"))).isEqualTo(2.5);
        assertThat(ProductMatchingService.maxPriceRatio(true, false)).isLessThan(ProductMatchingService.maxPriceRatio(false, false));
    }

    @Test
    void editDistanceToleratesOneTypo() {
        assertThat(ProductMatchingService.editDistanceAtMost("KONKENTRAT", "KONKETRAT", 1)).isTrue();
        assertThat(ProductMatchingService.editDistanceAtMost("LAVANDA", "REGULAR", 1)).isFalse();
    }
}
