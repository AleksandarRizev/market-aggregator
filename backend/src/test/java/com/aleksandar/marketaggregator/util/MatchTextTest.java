package com.aleksandar.marketaggregator.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MatchTextTest {

    @Test
    void foldsCyrillicAndLatinSpellingsTogether() {
        assertThat(MatchText.fold("NUTELLA")).isEqualTo(MatchText.fold("НУТЕЛА"));
        assertThat(MatchText.fold("COCA")).isEqualTo(MatchText.fold("КОКА"));
        assertThat(MatchText.fold("CEDEVITA")).isEqualTo(MatchText.fold("ЦЕДЕВИТА"));
        assertThat(MatchText.fold("JACOBS")).isEqualTo(MatchText.fold("ЈАКОБС"));
    }

    @Test
    void keepsAbbreviationsAndDropsThePackageNumber() {
        Quantity quantity = QuantityParser.fromUnitPrice(new java.math.BigDecimal("75"), "100 гр = 26.78 ден.").orElseThrow();
        MatchText.Signature signature = MatchText.signature("ТОРТ. ДОРА КАКАО ФИЛ280", quantity);

        assertThat(signature.tokens()).contains(MatchText.fold("ТОРТ"), MatchText.fold("ДОРА"), MatchText.fold("КАКАО"));
        assertThat(signature.isAbbreviation(MatchText.fold("ТОРТ"))).isTrue();
        assertThat(signature.numbers()).isEmpty();
        assertThat(signature.quantityKey()).isEqualTo("280G");
    }

    @Test
    void keepsPercentagesAsNumbers() {
        MatchText.Signature signature = MatchText.signature("МЛЕКО ЗБРЕГОВ 3,2% 1Л", QuantityParser.parse("1Л").orElseThrow());
        assertThat(signature.numbers()).containsExactly("3.2%");
        assertThat(signature.tokens()).doesNotContain(MatchText.fold("Л"));
    }

    @Test
    void readsSmallNumberWordsAsNumbers() {
        MatchText.Signature words = MatchText.signature("ФИНИШ КВАНТУМ СЕ ВО ЕДНО ЛИМОН 120/1", null);
        MatchText.Signature digits = MatchText.signature("ФИНИШ КВАНТУМ СЕ ВО 1 ЛИМОН", null);
        assertThat(words.numbers()).containsExactly("1");
        assertThat(digits.numbers()).containsExactly("1");
        assertThat(words.tokens()).isEqualTo(digits.tokens());
        assertThat(MatchText.signature("ВОДА РОСА ПЕТ 1.5Л", null).numbers()).doesNotContain("5");
    }
}
