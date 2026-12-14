package com.aleksandar.marketaggregator.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class PriceParserTest {

    @ParameterizedTest(name = "\"{0}\" -> {1}")
    @CsvSource(delimiter = '|', value = {
            "24ден.            | 24.00",
            "31 ден.           | 31.00",
            "145.00            | 145.00",
            "1.049             | 1049.00",
            "1.234,50          | 1234.50",
            "1,234.50          | 1234.50",
            "149,90 ден.       | 149.90",
            "119.00 -20.13%    | 119.00",
            "' 559 '           | 559.00"
    })
    void parsesPricesInMarketFormats(String text, String expected) {
        assertThat(PriceParser.parsePrice(text)).isEqualByComparingTo(new BigDecimal(expected));
    }

    @Test
    void returnsNullWithoutNumber() {
        assertThat(PriceParser.parsePrice("Продажна цена")).isNull();
        assertThat(PriceParser.parsePrice(null)).isNull();
    }

    @Test
    void parsesPercentages() {
        assertThat(PriceParser.parsePercent("119.00 -20.13%")).isEqualTo(20);
        assertThat(PriceParser.parsePercent("62 ден. Попуст:21%")).isEqualTo(21);
        assertThat(PriceParser.parsePercent("15 %")).isEqualTo(15);
        assertThat(PriceParser.parsePercent("без попуст")).isNull();
    }

    @Test
    void takesTheLastDateOfAPromotionPeriod() {
        assertThat(PriceParser.parseLastDate("01/09/2026 - 30/09/2026")).isEqualTo(LocalDate.of(2026, 9, 30));
        assertThat(PriceParser.parseLastDate("21.09.2026 до 27.09.2026")).isEqualTo(LocalDate.of(2026, 9, 27));
        assertThat(PriceParser.parseLastDate("")).isNull();
    }

    @Test
    void computesDiscountPercent() {
        assertThat(PriceParser.discountPercent(new BigDecimal("149"), new BigDecimal("119"))).isEqualTo(20);
        assertThat(PriceParser.discountPercent(new BigDecimal("100"), new BigDecimal("100"))).isNull();
        assertThat(PriceParser.discountPercent(null, new BigDecimal("10"))).isNull();
    }
}
