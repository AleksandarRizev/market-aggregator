package com.aleksandar.marketaggregator.util;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class QuantityParser {

    private static final String UNIT =
            "(КГ|KG|ГРАМ\\p{L}*|ГР|GR|Г|G|МЛ|ML|ЦЛ|CL|ДЛ|DL|ЛИТ\\p{L}*|ЛТ|LT|Л|L|ПАРЧ\\p{L}*|КОМ|БР|PCS|ПАР)";
    private static final String NUMBER = "(\\d+(?:[.,]\\d+)?)";
    private static final String END = "(?![\\p{L}\\d])";

    private static final Pattern MULTIPACK = Pattern.compile(
            "(\\d{1,3})\\s*[XХ×*]\\s*" + NUMBER + "\\s*" + UNIT + END);
    private static final String NOT_INSIDE_NUMBER = "(?<!\\d)(?<!\\d[.,])";
    private static final Pattern SINGLE = Pattern.compile(
            NOT_INSIDE_NUMBER + NUMBER + "\\s*" + UNIT + END);
    private static final Pattern TRAILING_LITRES = Pattern.compile(
            NOT_INSIDE_NUMBER + "(0[.,]\\d{1,3}|[1-5][.,]\\d{1,2})\\s*$");
    private static final Pattern PACK_COUNT = Pattern.compile("(?<![\\d.,])(\\d{1,3})\\s*/\\s*1(?![\\d.,])");
    private static final Pattern PLUS_PACK = Pattern.compile("(?<![\\d.,])\\d\\s*\\+\\s*\\d(?![\\d.,])");

    private QuantityParser() {
    }

    public static Optional<Quantity> parse(String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        String text = TextNormalizer.upper(TextNormalizer.fixMixedScript(name));

        Matcher multi = MULTIPACK.matcher(text);
        if (multi.find()) {
            int pack = Integer.parseInt(multi.group(1));
            Optional<Quantity> single = toQuantity(multi.group(2), multi.group(3), 1);
            if (single.isPresent() && pack > 1 && pack <= 100) {
                return Optional.of(new Quantity(single.get().amount(), single.get().baseUnit(), pack));
            }
        }
        Matcher m = SINGLE.matcher(text);
        while (m.find()) {
            Optional<Quantity> q = toQuantity(m.group(1), m.group(2), 1);
            if (q.isPresent()) {
                return q;
            }
        }
        Matcher trailing = TRAILING_LITRES.matcher(text.trim());
        if (trailing.find()) {
            return toQuantity(trailing.group(1), "Л", 1);
        }
        int packCount = packCount(text);
        if (packCount > 1) {
            return toQuantity(String.valueOf(packCount), "ПАРЧЕ", 1);
        }
        return Optional.empty();
    }

    private static int packCount(String upperText) {
        Matcher m = PACK_COUNT.matcher(upperText);
        if (m.find()) {
            int n = Integer.parseInt(m.group(1));
            return n >= 2 ? n : 1;
        }
        return 1;
    }

    public static boolean hasPackHint(String name) {
        if (name == null || name.isBlank()) {
            return false;
        }
        String text = TextNormalizer.upper(name);
        int pack = packCount(text);
        return (pack > 1 && pack <= 12) || PLUS_PACK.matcher(text).find();
    }

    private static final Pattern BASE_THEN_PRICE = Pattern.compile(
            "(\\d+(?:[.,]\\d+)?)\\s*" + UNIT + "\\s*[:=]+\\s*=?\\s*(\\d+(?:[.,]\\d+)?)");
    private static final Pattern PRICE_THEN_BASE = Pattern.compile(
            "^\\s*(\\d+(?:[.,]\\d+)?)\\s+(\\d+(?:[.,]\\d+)?)\\s*" + UNIT + END);
    private static final Pattern PRICE_PER_UNIT = Pattern.compile(
            "(\\d+(?:[.,]\\d+)?)\\s*ДЕН\\.?\\s*/\\s*(КГ|KG|ЛИТ\\p{L}*|ЛТ|Л|L|ПАРЧ\\p{L}*|КОМ)" + END);
    private static final Pattern PRICE_PER_PIECE = Pattern.compile(
            "^\\s*(\\d+(?:[.,]\\d+)?)\\s*(ПАРЧ\\p{L}*|КОМ)\\.?\\s*$");

    public static Optional<Quantity> fromUnitPrice(BigDecimal price, String unitPriceText) {
        if (price == null || price.signum() <= 0 || unitPriceText == null || unitPriceText.isBlank()) {
            return Optional.empty();
        }
        String text = TextNormalizer.upper(TextNormalizer.fixMixedScript(unitPriceText));
        String base;
        String unit;
        String unitPrice;
        Matcher m;
        if ((m = BASE_THEN_PRICE.matcher(text)).find()) {
            base = m.group(1);
            unit = m.group(2);
            unitPrice = m.group(3);
        } else if ((m = PRICE_THEN_BASE.matcher(text)).find()) {
            unitPrice = m.group(1);
            base = m.group(2);
            unit = m.group(3);
        } else if ((m = PRICE_PER_UNIT.matcher(text)).find()) {
            unitPrice = m.group(1);
            base = "1";
            unit = m.group(2);
        } else if ((m = PRICE_PER_PIECE.matcher(text)).find()) {
            unitPrice = m.group(1);
            base = "1";
            unit = m.group(2);
        } else {
            return Optional.empty();
        }
        Optional<Quantity> baseQuantity = toQuantity(base, unit, 1);
        BigDecimal perBase;
        try {
            perBase = new BigDecimal(unitPrice.replace(',', '.'));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
        if (baseQuantity.isEmpty() || perBase.signum() <= 0) {
            return Optional.empty();
        }
        if (Quantity.PIECES.equals(baseQuantity.get().baseUnit())) {
            return pieceCount(price, perBase, baseQuantity.get().amount(), unitPrice);
        }
        double total = price.doubleValue() / perBase.doubleValue() * baseQuantity.get().amount().doubleValue();
        double tolerance = total * (0.005 / perBase.doubleValue()) + 0.5;
        long amount = snap(total, tolerance);
        if (amount < 5 || amount > 50_000) {
            return Optional.empty();
        }
        return Optional.of(new Quantity(BigDecimal.valueOf(amount), baseQuantity.get().baseUnit(), 1));
    }

    private static Optional<Quantity> pieceCount(BigDecimal price, BigDecimal perBase, BigDecimal baseAmount,
                                                 String printedUnitPrice) {
        double perPiece = perBase.doubleValue() / baseAmount.doubleValue();
        double total = price.doubleValue();
        if (total / perPiece < 1.5) {
            return Optional.empty();
        }
        int dot = Math.max(printedUnitPrice.indexOf('.'), printedUnitPrice.indexOf(','));
        int decimals = dot < 0 ? 0 : printedUnitPrice.length() - dot - 1;
        double step = Math.pow(10, -decimals) / baseAmount.doubleValue();
        double highest = total / Math.max(perPiece - step / 2, 1e-9);
        double lowest = total / (perPiece + step);
        long first = (long) Math.floor(lowest) + 1;
        long last = (long) Math.floor(highest + 1e-9);
        if (first != last || first < 2 || first > 500) {
            return Optional.empty();
        }
        return Optional.of(new Quantity(BigDecimal.valueOf(first), Quantity.PIECES, 1));
    }

    private static long snap(double value, double tolerance) {
        for (int step : new int[]{100, 50, 10, 5}) {
            long candidate = Math.round(value / step) * step;
            if (candidate > 0 && Math.abs(candidate - value) <= tolerance) {
                return candidate;
            }
        }
        return Math.round(value);
    }

    private static final Pattern SOLD_BY_WEIGHT = Pattern.compile("(?<![\\p{L}\\d])(КГ|КРГ|КГР|KG)\\.?\\s*$");

    public static Optional<Quantity> soldByWeight(String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        String text = TextNormalizer.upper(TextNormalizer.fixMixedScript(name)).trim();
        return SOLD_BY_WEIGHT.matcher(text).find() ? toQuantity("1", "КГ", 1) : Optional.empty();
    }

    public static String strip(String upperText) {
        String withoutMulti = MULTIPACK.matcher(upperText).replaceAll(" ");
        String withoutPack = PACK_COUNT.matcher(withoutMulti).replaceAll(" ");
        return SINGLE.matcher(withoutPack).replaceAll(" ");
    }

    private static Optional<Quantity> toQuantity(String number, String unit, int pack) {
        BigDecimal value;
        try {
            value = new BigDecimal(number.replace(',', '.'));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
        if (value.signum() <= 0) {
            return Optional.empty();
        }
        String u = unit.toUpperCase();
        BigDecimal amount;
        String base;
        if (u.equals("КГ") || u.equals("KG")) {
            amount = value.multiply(BigDecimal.valueOf(1000));
            base = Quantity.GRAMS;
        } else if (u.startsWith("ГР") || u.equals("GR") || u.equals("Г") || u.equals("G")) {
            amount = value;
            base = Quantity.GRAMS;
        } else if (u.equals("МЛ") || u.equals("ML")) {
            amount = value;
            base = Quantity.MILLILITRES;
        } else if (u.equals("ЦЛ") || u.equals("CL")) {
            amount = value.multiply(BigDecimal.TEN);
            base = Quantity.MILLILITRES;
        } else if (u.equals("ДЛ") || u.equals("DL")) {
            amount = value.multiply(BigDecimal.valueOf(100));
            base = Quantity.MILLILITRES;
        } else if (u.startsWith("ЛИТ") || u.equals("ЛТ") || u.equals("LT") || u.equals("Л") || u.equals("L")) {
            amount = value.multiply(BigDecimal.valueOf(1000));
            base = Quantity.MILLILITRES;
        } else {
            amount = value;
            base = Quantity.PIECES;
        }
        amount = amount.stripTrailingZeros();
        if (amount.scale() < 0) {
            amount = amount.setScale(0);
        }
        if (base.equals(Quantity.PIECES) && amount.compareTo(BigDecimal.valueOf(500)) > 0) {
            return Optional.empty();
        }
        if (amount.compareTo(BigDecimal.valueOf(100_000)) > 0) {
            return Optional.empty();
        }
        return Optional.of(new Quantity(amount, base, pack));
    }
}
