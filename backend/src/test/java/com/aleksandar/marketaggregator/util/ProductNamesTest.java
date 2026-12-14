package com.aleksandar.marketaggregator.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ProductNamesTest {

    private static String key(String name) {
        return ProductNames.matchKey(name, QuantityParser.parse(name).orElse(null));
    }

    @Test
    void prettifiesUpperCaseNames() {
        assertThat(ProductNames.prettify("СОНЧЕВА ДОЛИНА ОРИЗ 900 ГР")).isEqualTo("Сончева Долина Ориз 900 гр");
        assertThat(ProductNames.prettify("ЧАЈ ОД НАНЕ СО ЛИМОН")).isEqualTo("Чај од Нане со Лимон");
        assertThat(ProductNames.prettify("КОКА-КОЛА 0,5Л")).isEqualTo("Кока-Кола 0,5л");
        assertThat(ProductNames.prettify("ВИНО JP ШЕНЕТ")).isEqualTo("Вино JP Шенет");
    }

    @Test
    void matchKeyIgnoresWordOrderCaseAndPunctuation() {
        assertThat(key("ЛАЗАР ТЕМЈАНИКА ВИНО 0,75Л"))
                .isEqualTo(key("Вино Лазар Темјаника 0.75л"))
                .isEqualTo(key("ВИНО, ЛАЗАР - ТЕМЈАНИКА 750 МЛ"));
    }

    @Test
    void matchKeyRepairsLatinLookalikesInCyrillicWords() {
        assertThat(key("MЛEKO ЗБРЕГОВ 1Л")).isEqualTo(key("МЛЕКО ЗБРЕГОВ 1Л"));
    }

    @Test
    void differentPackageSizesNeverMatch() {
        assertThat(key("НУТЕЛА 400Г")).isNotEqualTo(key("НУТЕЛА 750Г"));
    }

    @Test
    void genericNamesAreNotMatched() {
        assertThat(key("ЛЕБ")).isNull();
    }

    @Test
    void extractsBrandFromKamDescriptions() {
        assertThat(ProductNames.brandFromDescription("MILORD ЖЕЛЕ БОНБОНИ")).isEqualTo("Milord");
        assertThat(ProductNames.brandFromDescription("ОСОГОВО СИРЕЊЕ ОВЧО")).isNull();
    }
}
