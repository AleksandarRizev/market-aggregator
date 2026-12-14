package com.aleksandar.marketaggregator.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TextNormalizerTest {

    @Test
    void fixesMixedScriptOnlyInsideCyrillicWords() {
        assertThat(TextNormalizer.fixMixedScript("MЛEKO MILKA")).isEqualTo("МЛЕКО MILKA");
    }

    @Test
    void transliteratesMacedonianCyrillicToLatin() {
        assertThat(TextNormalizer.cyrillicToLatin("Ѓорче Петров, Џем, Шеќер")).isEqualTo("GJORCHE PETROV, DZHEM, SHEKJER");
    }

    @Test
    void transliteratesTypedLatinToCyrillic() {
        assertThat(TextNormalizer.latinToCyrillic("mleko")).isEqualTo("млеко");
        assertThat(TextNormalizer.latinToCyrillic("chokolado")).isEqualTo("чоколадо");
        assertThat(TextNormalizer.latinToCyrillic("sirenje")).isEqualTo("сирење");
    }

    @Test
    void repairsLegacyKeyboardEncodingInCyrillicNames() {
        assertThat(TextNormalizer.repairLegacyEncoding("РАЈС БЕЗ ШЕ}ЕР 70Г")).isEqualTo("РАЈС БЕЗ ШЕЌЕР 70Г");
        assertThat(TextNormalizer.repairLegacyEncoding("Рајс без Ше}ер")).isEqualTo("Рајс без Шеќер");
        assertThat(TextNormalizer.repairLegacyEncoding("Чорапи Новогодишни `енски")).isEqualTo("Чорапи Новогодишни Женски");
        assertThat(TextNormalizer.repairLegacyEncoding("ЧАЈ ЛИМОНСКА ТРЕВА+|УМБИР")).isEqualTo("ЧАЈ ЛИМОНСКА ТРЕВА+ЃУМБИР");
        assertThat(TextNormalizer.repairLegacyEncoding("Компир во Мре`а Кгр")).isEqualTo("Компир во Мрежа Кгр");
    }

    @Test
    void repairsLegacyKeyboardEncodingInLatinNames() {
        assertThat(TextNormalizer.repairLegacyEncoding("^ar[av ZA Masa")).isEqualTo("Čaršav ZA Masa");
        assertThat(TextNormalizer.repairLegacyEncoding("Tropalka ZA Bebe ME^E")).isEqualTo("Tropalka ZA Bebe MEČE");
        assertThat(TextNormalizer.repairLegacyEncoding("SET Formi ZA Kola^i")).isEqualTo("SET Formi ZA Kolači");
    }

    @Test
    void removesQuestionMarksLeftByUnencodableCharacters() {
        assertThat(TextNormalizer.repairLegacyEncoding("ЗОГИ??БАТАК БЕЗ КОСКА")).isEqualTo("ЗОГИ БАТАК БЕЗ КОСКА");
        assertThat(TextNormalizer.repairLegacyEncoding("Топ Ајвар? Лут 660г")).isEqualTo("Топ Ајвар Лут 660г");
    }

    @Test
    void repairsAbbreviationsAndALoneBacktick() {
        assertThat(TextNormalizer.repairLegacyEncoding("ЛЕБ СТОЛЕТЕН `.Л ПЕКАРА 500 ГР.")).isEqualTo("ЛЕБ СТОЛЕТЕН Ж.Л ПЕКАРА 500 ГР.");
        assertThat(TextNormalizer.repairLegacyEncoding("ТОНУС ЛЕБ ОБИЧЕН 450Г `.ЦЕНТАР")).isEqualTo("ТОНУС ЛЕБ ОБИЧЕН 450Г Ж.ЦЕНТАР");
        assertThat(TextNormalizer.repairLegacyEncoding("МОШУС МЕЏИК ЛОВЕ ПАРФЕМ 45МЛ `")).isEqualTo("МОШУС МЕЏИК ЛОВЕ ПАРФЕМ 45МЛ Ж");
        assertThat(TextNormalizer.repairLegacyEncoding("Леб Столетен `.л Пекара")).isEqualTo("Леб Столетен Ж.л Пекара");
    }

    @Test
    void leavesNormalNamesAndLoneSymbolsAlone() {
        assertThat(TextNormalizer.repairLegacyEncoding("МЛЕКО 3,2% 1Л")).isEqualTo("МЛЕКО 3,2% 1Л");
        assertThat(TextNormalizer.repairLegacyEncoding("СОК 1 | 2")).isEqualTo("СОК 1 | 2");
    }

    @Test
    void buildsUrlSlugs() {
        assertThat(TextNormalizer.slugify("Млеко 3,2% 1л", 80)).isEqualTo("mleko-3-2-1l");
        assertThat(TextNormalizer.slugify("   ", 80)).isEqualTo("proizvod");
    }

    @Test
    void externalIdIsStableAcrossFormatting() {
        assertThat(TextNormalizer.externalIdOf("  Млеко   1л "))
                .isEqualTo(TextNormalizer.externalIdOf("МЛЕКО 1Л"));
    }
}
