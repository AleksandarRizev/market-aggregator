package com.aleksandar.marketaggregator.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

public record Quantity(BigDecimal amount, String baseUnit, int packCount) {

    public static final String GRAMS = "g";
    public static final String MILLILITRES = "ml";
    public static final String PIECES = "pcs";

    public String key() {
        String base = amount.stripTrailingZeros().toPlainString() + baseUnit.toUpperCase(Locale.ROOT);
        return packCount > 1 ? packCount + "X" + base : base;
    }

    public String display() {
        String single = displaySingle();
        return packCount > 1 ? packCount + " × " + single : single;
    }

    private String displaySingle() {
        BigDecimal thousand = BigDecimal.valueOf(1000);
        return switch (baseUnit) {
            case GRAMS -> amount.compareTo(thousand) >= 0
                    ? format(amount.divide(thousand, 3, RoundingMode.HALF_UP)) + " кг"
                    : format(amount) + " г";
            case MILLILITRES -> amount.compareTo(thousand) >= 0
                    ? format(amount.divide(thousand, 3, RoundingMode.HALF_UP)) + " л"
                    : format(amount) + " мл";
            default -> format(amount) + " ком.";
        };
    }

    public BigDecimal total() {
        return amount.multiply(BigDecimal.valueOf(packCount));
    }

    public BigDecimal unitPrice(BigDecimal price) {
        BigDecimal total = total();
        if (price == null || total.signum() <= 0) {
            return null;
        }
        BigDecimal units = PIECES.equals(baseUnit) ? total : total.divide(BigDecimal.valueOf(1000), 6, RoundingMode.HALF_UP);
        return price.divide(units, 2, RoundingMode.HALF_UP);
    }

    public String unitPriceLabel() {
        return switch (baseUnit) {
            case GRAMS -> "кг";
            case MILLILITRES -> "л";
            default -> "ком.";
        };
    }

    private static String format(BigDecimal value) {
        DecimalFormat df = new DecimalFormat("#,##0.###", DecimalFormatSymbols.getInstance(Locale.forLanguageTag("mk")));
        df.setGroupingUsed(false);
        return df.format(value);
    }
}
