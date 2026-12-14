package com.aleksandar.marketaggregator.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PriceParser {

    private static final Pattern NUMBER = Pattern.compile("\\d[\\d.,\\s]*");
    private static final Pattern PERCENT = Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*%");
    private static final Pattern DATE = Pattern.compile("(\\d{1,2})[./](\\d{1,2})[./](\\d{4})");

    private PriceParser() {
    }

    public static BigDecimal parsePrice(String text) {
        if (text == null) {
            return null;
        }
        Matcher m = NUMBER.matcher(text);
        if (!m.find()) {
            return null;
        }
        String number = m.group().replaceAll("\\s", "");
        number = number.replaceAll("[.,]+$", "");
        if (number.isEmpty()) {
            return null;
        }
        int lastDot = number.lastIndexOf('.');
        int lastComma = number.lastIndexOf(',');
        String normalized;
        if (lastDot >= 0 && lastComma >= 0) {
            char decimal = lastDot > lastComma ? '.' : ',';
            char thousands = decimal == '.' ? ',' : '.';
            normalized = number.replace(String.valueOf(thousands), "").replace(decimal, '.');
        } else if (lastComma >= 0) {
            normalized = isThousandsGrouping(number, ',') ? number.replace(",", "") : number.replace(',', '.');
        } else if (lastDot >= 0) {
            normalized = isThousandsGrouping(number, '.') ? number.replace(".", "") : number;
        } else {
            normalized = number;
        }
        try {
            return new BigDecimal(normalized).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static boolean isThousandsGrouping(String number, char separator) {
        String[] parts = number.split(Pattern.quote(String.valueOf(separator)));
        if (parts.length < 2 || parts[0].isEmpty() || parts[0].length() > 3) {
            return false;
        }
        for (int i = 1; i < parts.length; i++) {
            if (parts[i].length() != 3) {
                return false;
            }
        }
        return true;
    }

    public static Integer parsePercent(String text) {
        if (text == null) {
            return null;
        }
        Matcher m = PERCENT.matcher(text);
        if (!m.find()) {
            return null;
        }
        BigDecimal value = new BigDecimal(m.group(1).replace(',', '.'));
        int percent = value.setScale(0, RoundingMode.HALF_UP).intValue();
        return percent > 0 && percent < 100 ? percent : null;
    }

    public static LocalDate parseLastDate(String text) {
        if (text == null) {
            return null;
        }
        Matcher m = DATE.matcher(text);
        LocalDate last = null;
        while (m.find()) {
            try {
                last = LocalDate.of(Integer.parseInt(m.group(3)), Integer.parseInt(m.group(2)),
                        Integer.parseInt(m.group(1)));
            } catch (DateTimeException ignored) {
            }
        }
        return last;
    }

    public static Integer discountPercent(BigDecimal regular, BigDecimal discounted) {
        if (regular == null || discounted == null || regular.signum() <= 0 || discounted.compareTo(regular) >= 0) {
            return null;
        }
        BigDecimal percent = regular.subtract(discounted)
                .multiply(BigDecimal.valueOf(100))
                .divide(regular, 0, RoundingMode.HALF_UP);
        int value = percent.intValue();
        return value > 0 ? value : null;
    }
}
