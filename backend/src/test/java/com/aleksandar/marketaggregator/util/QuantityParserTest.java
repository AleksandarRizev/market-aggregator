package com.aleksandar.marketaggregator.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class QuantityParserTest {

    @ParameterizedTest(name = "\"{0}\" -> {1} / {2}")
    @CsvSource(delimiter = '|', value = {
            "ЗБРЕГОВ МЛЕКО 0,9% 1Л ЛАЈТ               | 1000ML    | 1 л",
            "СОНЧЕВА ДОЛИНА ОРИЗ 900 ГР               | 900G      | 900 г",
            "УЗО МИНИ 0.2Л 40%                        | 200ML     | 200 мл",
            "СИРЕЊЕ ОВЧО ОСОГОВО 1КГ                  | 1000G     | 1 кг",
            "ВОДА 1,5Л                                | 1500ML    | 1,5 л",
            "БОВИН ПИНО НОАР 0.75                     | 750ML     | 750 мл",
            "MIDI ТОРТИЧКИ 10 Х 28 ГР                 | 10X28G    | 10 × 28 г",
            "ЖИТАРКИ СО 40% ФИЛ ЧОК.175ГР ОХО         | 175G      | 175 г",
            "ВЛАЖНИ МАРАМИЦИ 72 ПАРЧИЊА               | 72PCS     | 72 ком.",
            "Detergent Persil 2.7L                    | 2700ML    | 2,7 л"
    })
    void parsesPackageSizes(String name, String key, String display) {
        Quantity quantity = QuantityParser.parse(name).orElseThrow();
        assertThat(quantity.key()).isEqualTo(key);
        assertThat(quantity.display()).isEqualTo(display);
    }

    @ParameterizedTest(name = "{0} ден. at \"{1}\" -> {2}")
    @CsvSource(delimiter = '|', value = {
            "75    | 100 гр = 26.78 ден.   | 280G",
            "145   | 100 ГР: =16.11ДЕН     | 900G",
            "31    | 100мл = 7.75 ден.     | 400ML",
            "145   | 96.67 100МЛ           | 150ML",
            "290   | 580 ден/кг            | 500G"
    })
    void derivesPackageSizeFromUnitPrice(String price, String unitPrice, String key) {
        Quantity quantity = QuantityParser.fromUnitPrice(new BigDecimal(price), unitPrice).orElseThrow();
        assertThat(quantity.key()).isEqualTo(key);
    }

    @Test
    void ignoresPieceBasedOrMissingUnitPrices() {
        assertThat(QuantityParser.fromUnitPrice(new BigDecimal("82"), "1 ПАРЧЕ =82ДЕН")).isEmpty();
        assertThat(QuantityParser.fromUnitPrice(new BigDecimal("559"), "559 ден/сет")).isEmpty();
        assertThat(QuantityParser.fromUnitPrice(new BigDecimal("50"), "")).isEmpty();
    }

    @Test
    void ignoresNamesWithoutQuantity() {
        assertThat(QuantityParser.parse("БАНАНА")).isEmpty();
        assertThat(QuantityParser.parse("ЧОКОЛАДО 2+1 ГРАТИС")).isEmpty();
    }

    @Test
    void computesUnitPricePerKilogramOrLitre() {
        Quantity quantity = QuantityParser.parse("ПУТЕР 250Г").orElseThrow();
        assertThat(quantity.unitPrice(new BigDecimal("100"))).isEqualByComparingTo("400.00");
        assertThat(quantity.unitPriceLabel()).isEqualTo("кг");
    }

    @Test
    void readsPackCountsWrittenAsNOverOne() {
        assertThat(QuantityParser.parse("ФИНИШ ТАБЛЕТИ КВАНТУМ СЕ ВО ЕДНО 18/1 ЛИМОН").orElseThrow().key()).isEqualTo("18PCS");
        assertThat(QuantityParser.parse("ФИНИШ ТАБЛЕТИ УЛТИМЕЈТ ПЛУС ОЛ ИН 1 ЛИМОН48/1").orElseThrow().key()).isEqualTo("48PCS");
        assertThat(QuantityParser.parse("ВОДА РОСА 0,5Л ПЕТ 6/1").orElseThrow().key()).isEqualTo("500ML");
        assertThat(QuantityParser.parse("ЧАЈ ФРАНК БОРОВНИЦА 20/1 55Г").orElseThrow().key()).isEqualTo("55G");
        assertThat(QuantityParser.parse("СВЕЌА СВЕТЛЕЧКА МАЛА 1/1 080")).isEmpty();
        assertThat(QuantityParser.parse("ЏЕМФИКС 2:1 25Г").orElseThrow().key()).isEqualTo("25G");
    }

    @Test
    void detectsPackHints() {
        assertThat(QuantityParser.hasPackHint("ВОДА РОСА 0,5Л ПЕТ 6/1")).isTrue();
        assertThat(QuantityParser.hasPackHint("ЈАНА ВОДА 1.5Л 5+1")).isTrue();
        assertThat(QuantityParser.hasPackHint("ПАЛМОЛИВ САПУН ОРХИДЕЈА 90Г 3+1 СЕТ")).isTrue();
        assertThat(QuantityParser.hasPackHint("ВОДА РОСА 0.5Л")).isFalse();
        assertThat(QuantityParser.hasPackHint("СВЕЌА 1/1")).isFalse();
        assertThat(QuantityParser.hasPackHint("ЧАЈ КАМИЛИЦА 20/1 20ГР")).isFalse();
    }

    @Test
    void derivesPieceCountsFromPiecePrices() {
        assertThat(QuantityParser.fromUnitPrice(new BigDecimal("365"), "1 ПАРЧЕ =20.28ДЕН").orElseThrow().key()).isEqualTo("18PCS");
        assertThat(QuantityParser.fromUnitPrice(new BigDecimal("1499"), "1 ПАРЧЕ =12.49ДЕН").orElseThrow().key()).isEqualTo("120PCS");
        assertThat(QuantityParser.fromUnitPrice(new BigDecimal("1050"), "13.64 ПАРЧЕ").orElseThrow().key()).isEqualTo("77PCS");
        assertThat(QuantityParser.fromUnitPrice(new BigDecimal("379"), "23 ден/парче").orElseThrow().key()).isEqualTo("16PCS");
        assertThat(QuantityParser.fromUnitPrice(new BigDecimal("1449"), "12 ден/парче")).isEmpty();
        assertThat(QuantityParser.fromUnitPrice(new BigDecimal("695"), "695 ден/парче")).isEmpty();
    }

    @Test
    void recognisesProductsSoldByWeight() {
        Quantity perKg = QuantityParser.soldByWeight("ОСОГОВСКО ОВЧО СИРЕЊЕ ВАКУМ КГ").orElseThrow();
        assertThat(perKg.unitPrice(new BigDecimal("429"))).isEqualByComparingTo("429");
        assertThat(QuantityParser.soldByWeight("Кашкавал Овчи Осоговски Вакуум Крг")).isPresent();
        assertThat(QuantityParser.soldByWeight("КГ МЛЕКО")).isEmpty();
        assertThat(QuantityParser.soldByWeight("ШУНКА ПИЛЕШКА")).isEmpty();
    }

    @Test
    void stripRemovesQuantities() {
        assertThat(QuantityParser.strip("МЛЕКО 1Л 3.2%").trim()).isEqualTo("МЛЕКО   3.2%".trim());
    }
}
