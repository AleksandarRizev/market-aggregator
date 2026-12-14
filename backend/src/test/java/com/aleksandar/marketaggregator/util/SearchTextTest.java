package com.aleksandar.marketaggregator.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SearchTextTest {

    @Test
    void cyrillicAndLatinSpellingsShareOneKey() {
        assertThat(SearchText.key("Нутела 750 гр")).isEqualTo("NUTELA 750 GR");
        assertThat(SearchText.tokens("nutella")).containsExactly("NUTELA");
        assertThat(SearchText.tokens("coca cola")).containsExactly("KOKA", "KOLA");
        assertThat(SearchText.key("Кока Кола 2л")).isEqualTo("KOKA KOLA 2 L");
    }

    @Test
    void splitsNumbersFromUnits() {
        assertThat(SearchText.tokens("1kg")).containsExactly("1", "KG");
        assertThat(SearchText.tokens("1кг")).containsExactly("1", "KG");
    }

    @Test
    void handlesEmptyInput() {
        assertThat(SearchText.key(null)).isNull();
        assertThat(SearchText.tokens("  ")).isEmpty();
    }
}
