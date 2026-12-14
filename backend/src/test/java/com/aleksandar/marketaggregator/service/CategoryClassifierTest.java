package com.aleksandar.marketaggregator.service;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class CategoryClassifierTest {

    private static CategoryClassifier classifier;

    @BeforeAll
    static void loadRules() {
        classifier = new CategoryClassifier();
    }

    @ParameterizedTest(name = "{1} -> {2}")
    @CsvSource(delimiter = '|', nullValues = "-", value = {
            "ОРИЗ                                     | СОНЧЕВА ДОЛИНА ОРИЗ 900 ГР             | oriz-meshunki",
            "ДЕТЕРГЕНТИ - ОМЕКНУВАЧИ ЗА АЛИШТА        | ЛЕНОР СВЕЖИНА 1Л                        | omeknuvachi",
            "ДЕТЕРГЕНТИ - ДЕТЕРГ.ЗА МАШ. МИЕЊЕ САДОВИ | ФИНИШ ТАБЛЕТИ 40/1                      | sadovi",
            "ТЕЧЕН ДЕТЕРГЕНТ ЗА ПЕРЕЊЕ АЛИШТА         | ПЕРСИЛ ГЕЛ 2.7Л                         | deterdzenti",
            "АЛКОХОЛНИ ПИЈАЛОЦИ - ВИНО                | ЛАЗАР ТЕМЈАНИКА 0.75Л                   | vino",
            "МЛЕКО/ЛОСИОН ЗА ТЕЛО                     | НИВЕА БОДИ 400МЛ                        | nega-koza",
            "-                                        | ЈОГУРТ ЈАГОДА 500Г                      | jogurt",
            "-                                        | ЧОКОЛАДЕН СЛАДОЛЕД 1Л                   | sladoled",
            "-                                        | СОК ОД ЈАБОЛКО 1Л                       | negazirani-sokovi",
            "-                                        | ЈАБОЛКА ЗЛАТЕН ДЕЛИШЕС                  | svezho-ovoshje",
            "-                                        | ПАСТА ЗА ЗАБИ КОЛГЕЈТ 75МЛ              | oralna-higiena",
            "-                                        | КИСЕЛО МЛЕКО БУЧЕН КОЗЈАК 400МЛ         | jogurt",
            "-                                        | ТОАЛЕТНА ВОДА ЗА МАЖИ 100МЛ             | parfemi",
            "-                                        | ЗБРЕГОВ МЛЕКО 3.2% 1Л                   | mleko",
            "-                                        | МИЛКА ЧОКОЛАДО СО ЛЕШНИЦИ 100Г          | chokoladi",
            "-                                        | ПИЛЕШКА ВИРШЛА 400Г                     | virshli",
            "-                                        | ПИЛЕШКИ ГРАДИ КГ                        | svezho-meso",
            "-                                        | COCA COLA 0.5L                          | gazirani-sokovi",
            "-                                        | ДЕТЕРГ.ЗА MAШИНСКО ПЕРЕЊЕ               | deterdzenti"
    })
    void classifiesProducts(String rawCategory, String name, String expectedSlug) {
        assertThat(classifier.classify(rawCategory, name)).isEqualTo(expectedSlug);
    }

    @Test
    void unknownProductsFallBackToOther() {
        assertThat(classifier.classify(null, "XYZ 123")).isEqualTo(CategoryClassifier.FALLBACK_SLUG);
    }

    @Test
    void ignoredPhrasesDoNotDecideTheCategory() {
        assertThat(classifier.classify(null, "СОК БЕЗ ШЕЌЕР 1Л")).isEqualTo("negazirani-sokovi");
    }
}
