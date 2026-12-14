package com.aleksandar.marketaggregator.service;

import com.aleksandar.marketaggregator.config.AppProperties;
import com.aleksandar.marketaggregator.repository.MarketProductRepository;
import com.aleksandar.marketaggregator.repository.PriceAlertRepository;
import com.aleksandar.marketaggregator.repository.ProductRepository;
import com.aleksandar.marketaggregator.repository.UserFavouriteRepository;
import com.aleksandar.marketaggregator.util.MatchText;
import com.aleksandar.marketaggregator.util.MatchText.Signature;
import com.aleksandar.marketaggregator.util.ProductNames;
import com.aleksandar.marketaggregator.util.Quantity;
import com.aleksandar.marketaggregator.util.QuantityParser;
import com.aleksandar.marketaggregator.util.SearchText;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Slf4j
@Service
public class ProductMatchingService {

    private static final double MIN_BLOCKING_IDF = 3.0;
    private static final double MIN_RARE_IDF = 4.5;
    private static final int MAX_POSTING_LIST = 400;
    private static final String NO_QUANTITY = "-";
    private static final double DISTINCTIVE_IDF = 5.5;
    static final double MAX_PRICE_RATIO = 2.5;
    static final double MAX_PRICE_RATIO_PACK_MISMATCH = 1.8;
    private static final double QUANTITY_TOLERANCE = 0.15;
    private static final List<String> EXTRA_FLAVOUR_STEMS = List.of(
            "VANIL", "KARAMEL", "KOKOS", "MENT", "NANE", "KIMET", "LAJT", "LIGHT", "ZERO", "ZIRO",
            "PIKANT", "KHOKOLADIR", "KHOKO");

    public record MatchSample(Long targetId, String targetName, List<String> otherNames, double score) {
    }

    public record SplitSample(Long productId, List<String> keptNames, List<String> removedNames) {
    }

    public record RematchReport(boolean dryRun,
                                int splits,
                                int productsBefore,
                                int candidatePairs,
                                int merges,
                                int productsAfter,
                                long durationMs,
                                List<MatchSample> samples,
                                List<SplitSample> splitSamples) {
    }

    record OfferInfo(long offerId, String name, Quantity quantity, BigDecimal basePrice, boolean packHint) {
    }

    record Split(long productId, List<OfferInfo> kept, List<OfferInfo> removed) {
    }

    private static final class Item {
        final long productId;
        final Set<Long> markets = new HashSet<>();
        final List<Signature> signatures = new ArrayList<>();
        final List<String> names = new ArrayList<>();
        Long topCategoryId;
        boolean nameLocked;
        boolean matchLocked;
        Quantity quantity;
        final List<BigDecimal> basePrices = new ArrayList<>();
        final List<Boolean> packHints = new ArrayList<>();

        Item(long productId) {
            this.productId = productId;
        }

        String blockKey() {
            return quantity == null ? NO_QUANTITY : quantity.key();
        }
    }

    private record Score(double value, int sharedTokens, double maxSharedIdf) {
        static final Score ZERO = new Score(0, 0, 0);
    }

    private final MarketProductRepository marketProductRepository;
    private final ProductRepository productRepository;
    private final UserFavouriteRepository favouriteRepository;
    private final PriceAlertRepository alertRepository;
    private final CategoryClassifier classifier;
    private final ProductSplitter splitter;
    private final double threshold;

    public ProductMatchingService(MarketProductRepository marketProductRepository, ProductRepository productRepository,
                                  UserFavouriteRepository favouriteRepository, PriceAlertRepository alertRepository,
                                  CategoryClassifier classifier, ProductSplitter splitter, AppProperties properties) {
        this.marketProductRepository = marketProductRepository;
        this.productRepository = productRepository;
        this.favouriteRepository = favouriteRepository;
        this.alertRepository = alertRepository;
        this.classifier = classifier;
        this.splitter = splitter;
        this.threshold = properties.catalog().matchThreshold();
    }

    @Transactional
    public RematchReport rematch(boolean dryRun) {
        long start = System.currentTimeMillis();

        List<Split> splits = findInconsistentProducts(marketProductRepository.findMatchingInput());
        if (!dryRun && !splits.isEmpty()) {
            List<Long> offerIds = splits.stream().flatMap(s -> s.removed().stream()).map(OfferInfo::offerId).toList();
            splitter.split(marketProductRepository.findAllById(offerIds), false);
        }

        Map<Long, Item> items = loadItems();
        Map<String, Double> idf = inverseDocumentFrequencies(items.values());
        Matcher matcher = new Matcher(idf);

        Map<String, List<Item>> blocks = new HashMap<>();
        for (Item item : items.values()) {
            blocks.computeIfAbsent(item.blockKey(), k -> new ArrayList<>()).add(item);
        }
        List<long[]> pairs = new ArrayList<>();
        Map<Long, Double> scores = new HashMap<>();
        for (Map.Entry<String, List<Item>> block : blocks.entrySet()) {
            boolean noQuantity = block.getKey().equals(NO_QUANTITY);
            Map<String, List<Item>> postings = new HashMap<>();
            for (Item item : block.getValue()) {
                Set<String> tokens = new HashSet<>();
                item.signatures.forEach(s -> tokens.addAll(s.tokens()));
                for (String token : tokens) {
                    if (idf.getOrDefault(token, 0.0) >= MIN_BLOCKING_IDF) {
                        postings.computeIfAbsent(token, k -> new ArrayList<>()).add(item);
                    }
                }
            }
            Set<Long> seen = new HashSet<>();
            for (List<Item> posting : postings.values()) {
                if (posting.size() < 2 || posting.size() > MAX_POSTING_LIST) {
                    continue;
                }
                for (int i = 0; i < posting.size(); i++) {
                    for (int j = i + 1; j < posting.size(); j++) {
                        Item a = posting.get(i);
                        Item b = posting.get(j);
                        if (a.matchLocked || b.matchLocked || !Collections.disjoint(a.markets, b.markets)) {
                            continue;
                        }
                        long key = pairKey(a.productId, b.productId);
                        if (!seen.add(key)) {
                            continue;
                        }
                        double score = matcher.pairScore(a, b, noQuantity);
                        scores.put(key, score);
                        if (score >= threshold) {
                            pairs.add(new long[]{a.productId, b.productId});
                        }
                    }
                }
            }
        }
        pairs.sort(Comparator.comparingDouble((long[] p) -> scores.get(pairKey(p[0], p[1]))).reversed());

        Map<Long, Long> parent = new HashMap<>();
        Map<Long, List<Item>> clusters = new HashMap<>();
        for (Item item : items.values()) {
            parent.put(item.productId, item.productId);
            clusters.put(item.productId, new ArrayList<>(List.of(item)));
        }
        int merges = 0;
        for (long[] pair : pairs) {
            long ra = find(parent, pair[0]);
            long rb = find(parent, pair[1]);
            if (ra == rb) {
                continue;
            }
            List<Item> ca = clusters.get(ra);
            List<Item> cb = clusters.get(rb);
            if (!marketsDisjoint(ca, cb) || !allSimilar(ca, cb, matcher, scores)) {
                continue;
            }
            parent.put(rb, ra);
            ca.addAll(cb);
            clusters.remove(rb);
            merges++;
        }

        List<List<Item>> groups = clusters.values().stream().filter(g -> g.size() > 1).toList();
        List<MatchSample> samples = samples(groups, scores);
        if (!dryRun && !groups.isEmpty()) {
            apply(groups);
        }
        long duration = System.currentTimeMillis() - start;
        log.info("Re-matching{}: {} inconsistent products split, {} products, {} candidate pairs above {}, {} merges in {} ms",
                dryRun ? " (dry run)" : "", splits.size(), items.size(), pairs.size(), threshold, merges, duration);
        List<SplitSample> splitSamples = splits.stream()
                .limit(100)
                .map(s -> new SplitSample(s.productId(), s.kept().stream().map(OfferInfo::name).toList(),
                        s.removed().stream().map(OfferInfo::name).toList()))
                .toList();
        return new RematchReport(dryRun, splits.size(), items.size(), pairs.size(), merges, items.size() - merges,
                duration, samples, splitSamples);
    }

    double similarity(String nameA, String nameB, Map<String, Double> idf) {
        Item a = itemOf(1, nameA);
        Item b = itemOf(2, nameB);
        return new Matcher(idf).pairScore(a, b, a.quantity == null && b.quantity == null);
    }

    private static Item itemOf(long id, String name) {
        Item item = new Item(id);
        item.quantity = QuantityParser.parse(name).orElse(null);
        item.signatures.add(MatchText.signature(name, item.quantity));
        item.names.add(name);
        return item;
    }

    boolean wouldMatch(String nameA, String nameB, Map<String, Double> idf) {
        return similarity(nameA, nameB, idf) >= threshold;
    }

    private Map<Long, Item> loadItems() {
        Map<Long, Item> items = new LinkedHashMap<>();
        for (Object[] row : marketProductRepository.findMatchingInput()) {
            Long productId = (Long) row[0];
            Long marketId = (Long) row[1];
            String name = (String) row[2];
            String unitPriceText = (String) row[3];
            BigDecimal price = (BigDecimal) row[4];
            Long categoryId = (Long) row[5];
            Long parentCategoryId = (Long) row[6];
            Item item = items.computeIfAbsent(productId, Item::new);
            item.markets.add(marketId);
            item.nameLocked = (Boolean) row[7];
            item.matchLocked = (Boolean) row[8];
            item.basePrices.add(basePrice(price, (BigDecimal) row[9]));
            item.packHints.add(QuantityParser.hasPackHint(name));
            item.topCategoryId = parentCategoryId != null ? parentCategoryId : categoryId;
            Optional<Quantity> quantity = QuantityParser.parse(name)
                    .or(() -> QuantityParser.fromUnitPrice(price, unitPriceText));
            if (item.quantity == null) {
                item.quantity = quantity.orElse(null);
            }
            item.signatures.add(MatchText.signature(name, quantity.orElse(null)));
            item.names.add(name);
        }
        return items;
    }

    List<Split> findInconsistentProducts(List<Object[]> rows) {
        Map<Long, List<OfferInfo>> byProduct = new LinkedHashMap<>();
        for (Object[] row : rows) {
            String name = (String) row[2];
            BigDecimal price = (BigDecimal) row[4];
            Quantity quantity = QuantityParser.parse(name)
                    .or(() -> QuantityParser.fromUnitPrice(price, (String) row[3]))
                    .orElse(null);
            byProduct.computeIfAbsent((Long) row[0], k -> new ArrayList<>())
                    .add(new OfferInfo((Long) row[10], name, quantity, basePrice(price, (BigDecimal) row[9]),
                            QuantityParser.hasPackHint(name)));
        }
        List<Split> splits = new ArrayList<>();
        for (Map.Entry<Long, List<OfferInfo>> entry : byProduct.entrySet()) {
            List<OfferInfo> offers = entry.getValue();
            int n = offers.size();
            if (n < 2) {
                continue;
            }
            boolean[][] compatible = new boolean[n][n];
            int[] agreements = new int[n];
            boolean consistent = true;
            for (int i = 0; i < n; i++) {
                for (int j = i + 1; j < n; j++) {
                    boolean ok = compatible(offers.get(i), offers.get(j));
                    compatible[i][j] = compatible[j][i] = ok;
                    if (ok) {
                        agreements[i]++;
                        agreements[j]++;
                    } else {
                        consistent = false;
                    }
                }
            }
            if (consistent) {
                continue;
            }
            List<Integer> order = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                order.add(i);
            }
            order.sort(Comparator.comparingInt((Integer i) -> -agreements[i]).thenComparingInt(i -> i));
            List<Integer> kept = new ArrayList<>();
            for (int i : order) {
                if (kept.stream().allMatch(k -> compatible[k][i])) {
                    kept.add(i);
                }
            }
            List<OfferInfo> keptOffers = kept.stream().map(offers::get).toList();
            List<OfferInfo> removed = offers.stream().filter(o -> !keptOffers.contains(o)).toList();
            splits.add(new Split(entry.getKey(), keptOffers, removed));
        }
        return splits;
    }

    private static boolean compatible(OfferInfo a, OfferInfo b) {
        return quantitiesCompatible(a.quantity(), b.quantity())
                && priceRatio(a.basePrice(), b.basePrice()) <= maxPriceRatio(a.packHint(), b.packHint());
    }

    private static boolean pricesCompatible(Item a, Item b) {
        for (int i = 0; i < a.basePrices.size(); i++) {
            for (int j = 0; j < b.basePrices.size(); j++) {
                double limit = maxPriceRatio(a.packHints.get(i), b.packHints.get(j));
                if (priceRatio(a.basePrices.get(i), b.basePrices.get(j)) > limit) {
                    return false;
                }
            }
        }
        return true;
    }

    static double maxPriceRatio(boolean packHintA, boolean packHintB) {
        return packHintA == packHintB ? MAX_PRICE_RATIO : MAX_PRICE_RATIO_PACK_MISMATCH;
    }

    static boolean quantitiesCompatible(Quantity a, Quantity b) {
        if (a == null || b == null || !a.baseUnit().equals(b.baseUnit())) {
            return true;
        }
        double ta = a.total().doubleValue();
        double tb = b.total().doubleValue();
        return Math.max(ta, tb) <= Math.min(ta, tb) * (1 + QUANTITY_TOLERANCE);
    }

    static double priceRatio(BigDecimal a, BigDecimal b) {
        if (a == null || b == null || a.signum() <= 0 || b.signum() <= 0) {
            return 1;
        }
        double x = a.doubleValue();
        double y = b.doubleValue();
        return Math.max(x, y) / Math.min(x, y);
    }

    private static BigDecimal basePrice(BigDecimal current, BigDecimal regular) {
        return regular != null && current != null && regular.compareTo(current) > 0 ? regular : current;
    }

    private static Map<String, Double> inverseDocumentFrequencies(Iterable<Item> items) {
        Map<String, Integer> documentFrequency = new HashMap<>();
        int documents = 0;
        for (Item item : items) {
            for (Signature signature : item.signatures) {
                documents++;
                signature.tokens().forEach(t -> documentFrequency.merge(t, 1, Integer::sum));
            }
        }
        Map<String, Double> idf = new HashMap<>();
        double n = documents;
        documentFrequency.forEach((token, df) -> idf.put(token, Math.max(0.3, Math.log((n + 1) / (df + 1)))));
        return idf;
    }

    final class Matcher {

        private final Map<String, Double> idf;
        private final double unknownWeight;

        Matcher(Map<String, Double> idf) {
            this.idf = idf;
            this.unknownWeight = idf.values().stream().mapToDouble(Double::doubleValue).max().orElse(8.0);
        }

        private double weight(String token) {
            return idf.getOrDefault(token, unknownWeight);
        }

        double pairScore(Item a, Item b, boolean noQuantity) {
            if (a.quantity != null && b.quantity != null && !a.quantity.key().equals(b.quantity.key())) {
                return 0;
            }
            if (!pricesCompatible(a, b)) {
                return 0;
            }
            double best = 0;
            for (Signature sa : a.signatures) {
                for (Signature sb : b.signatures) {
                    Score s = score(sa, sb);
                    double value = s.value();
                    boolean nearlyIdentical = value >= 0.95;
                    if (s.maxSharedIdf() < MIN_RARE_IDF && !nearlyIdentical) {
                        value = 0;
                    }
                    if (noQuantity && (s.sharedTokens() < 2 || value < threshold + 0.1)) {
                        value = 0;
                    }
                    if (a.topCategoryId != null && b.topCategoryId != null && !a.topCategoryId.equals(b.topCategoryId)
                            && value < 0.9) {
                        value = 0;
                    }
                    best = Math.max(best, value);
                }
            }
            return best;
        }

        Score score(Signature a, Signature b) {
            if (!a.numbers().isEmpty() && !b.numbers().isEmpty() && Collections.disjoint(a.numbers(), b.numbers())) {
                return Score.ZERO;
            }
            Map<String, Double> weightA = new HashMap<>();
            Map<String, Double> weightB = new HashMap<>();
            a.tokens().forEach(t -> weightA.put(t, a.isAbbreviation(t) ? Math.min(weight(t), 3.0) : weight(t)));
            b.tokens().forEach(t -> weightB.put(t, b.isAbbreviation(t) ? Math.min(weight(t), 3.0) : weight(t)));

            Set<String> matchedA = new HashSet<>();
            Set<String> matchedB = new HashSet<>();
            double shared = 0;
            double maxShared = 0;
            int count = 0;
            for (String t : a.tokens()) {
                if (b.tokens().contains(t)) {
                    double w = weight(t);
                    shared += w;
                    maxShared = Math.max(maxShared, w);
                    count++;
                    matchedA.add(t);
                    matchedB.add(t);
                }
            }
            count += matchAbbreviations(a, b, matchedA, matchedB, weightA, weightB);
            count += matchAbbreviations(b, a, matchedB, matchedA, weightB, weightA);
            count += matchTypos(a, b, matchedA, matchedB, weightA, weightB);

            boolean distinctiveA = false;
            boolean distinctiveB = false;
            for (String t : a.tokens()) {
                if (!matchedA.contains(t)) {
                    if (isFlavour(t)) {
                        return Score.ZERO;
                    }
                    distinctiveA |= weight(t) >= DISTINCTIVE_IDF;
                }
            }
            for (String t : b.tokens()) {
                if (!matchedB.contains(t)) {
                    if (isFlavour(t)) {
                        return Score.ZERO;
                    }
                    distinctiveB |= weight(t) >= DISTINCTIVE_IDF;
                }
            }
            if (distinctiveA && distinctiveB) {
                return Score.ZERO;
            }
            for (String t : matchedA) {
                if (!b.tokens().contains(t)) {
                    shared += weightA.get(t);
                    maxShared = Math.max(maxShared, weightA.get(t));
                }
            }

            double total = weightA.values().stream().mapToDouble(Double::doubleValue).sum()
                    + weightB.values().stream().mapToDouble(Double::doubleValue).sum();
            if (total == 0 || count == 0) {
                return Score.ZERO;
            }
            boolean extraTypeA = a.tokens().stream().anyMatch(t -> !matchedA.contains(t) && classifier.isTypeWord(t));
            boolean extraTypeB = b.tokens().stream().anyMatch(t -> !matchedB.contains(t) && classifier.isTypeWord(t));
            if (extraTypeA && extraTypeB) {
                return Score.ZERO;
            }
            return new Score(Math.min(1.0, 2 * shared / total), count, maxShared);
        }

        private int matchTypos(Signature a, Signature b, Set<String> matchedA, Set<String> matchedB,
                               Map<String, Double> weightA, Map<String, Double> weightB) {
            int count = 0;
            for (String t : a.tokens()) {
                if (matchedA.contains(t) || t.length() < 5) {
                    continue;
                }
                for (String u : b.tokens()) {
                    if (!matchedB.contains(u) && u.length() >= 5 && editDistanceAtMost(t, u, t.length() >= 9 ? 2 : 1)) {
                        double w = Math.min(weight(t), weight(u));
                        weightA.put(t, w);
                        weightB.put(u, w);
                        matchedA.add(t);
                        matchedB.add(u);
                        count++;
                        break;
                    }
                }
            }
            return count;
        }

        private boolean isFlavour(String token) {
            if (classifier.isFlavourWord(token)) {
                return true;
            }
            for (String stem : EXTRA_FLAVOUR_STEMS) {
                if (token.startsWith(stem)) {
                    return true;
                }
            }
            return false;
        }

        private int matchAbbreviations(Signature from, Signature to, Set<String> matchedFrom, Set<String> matchedTo,
                                       Map<String, Double> weightFrom, Map<String, Double> weightTo) {
            int count = 0;
            for (String t : from.abbreviations()) {
                if (matchedFrom.contains(t)) {
                    continue;
                }
                for (String u : to.tokens()) {
                    if (!matchedTo.contains(u) && u.length() > t.length() && u.startsWith(t)) {
                        double w = weight(u);
                        weightFrom.put(t, w);
                        weightTo.put(u, w);
                        matchedFrom.add(t);
                        matchedTo.add(u);
                        count++;
                        break;
                    }
                }
            }
            return count;
        }
    }

    static boolean editDistanceAtMost(String a, String b, int max) {
        if (Math.abs(a.length() - b.length()) > max) {
            return false;
        }
        int[] previous = new int[b.length() + 1];
        int[] current = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            previous[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            current[0] = i;
            int rowMin = current[0];
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                current[j] = Math.min(Math.min(current[j - 1] + 1, previous[j] + 1), previous[j - 1] + cost);
                rowMin = Math.min(rowMin, current[j]);
            }
            if (rowMin > max) {
                return false;
            }
            int[] swap = previous;
            previous = current;
            current = swap;
        }
        return previous[b.length()] <= max;
    }

    private boolean allSimilar(List<Item> ca, List<Item> cb, Matcher matcher, Map<Long, Double> scores) {
        double minimum = threshold - 0.05;
        for (Item a : ca) {
            for (Item b : cb) {
                double s = scores.computeIfAbsent(pairKey(a.productId, b.productId),
                        k -> matcher.pairScore(a, b, a.quantity == null && b.quantity == null));
                if (s < minimum) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean marketsDisjoint(List<Item> ca, List<Item> cb) {
        Set<Long> markets = new HashSet<>();
        ca.forEach(i -> markets.addAll(i.markets));
        for (Item i : cb) {
            if (!Collections.disjoint(markets, i.markets)) {
                return false;
            }
        }
        return true;
    }

    private static long find(Map<Long, Long> parent, long id) {
        long root = id;
        while (parent.get(root) != root) {
            root = parent.get(root);
        }
        parent.put(id, root);
        return root;
    }

    private static long pairKey(long a, long b) {
        long low = Math.min(a, b);
        long high = Math.max(a, b);
        return low * 10_000_019L + high;
    }

    private void apply(List<List<Item>> groups) {
        List<Long> deleted = new ArrayList<>();
        for (List<Item> group : groups) {
            Item target = group.stream()
                    .max(Comparator.comparingInt((Item i) -> i.markets.size()).thenComparing(i -> -i.productId))
                    .orElseThrow();
            for (Item source : group) {
                if (source == target) {
                    continue;
                }
                marketProductRepository.reassignProduct(source.productId, target.productId);
                favouriteRepository.reassignProduct(source.productId, target.productId);
                alertRepository.reassignProduct(source.productId, target.productId);
                productRepository.inheritCuratedFields(source.productId, target.productId);
                deleted.add(source.productId);
            }
            if (!target.nameLocked) {
                List<String> names = new ArrayList<>();
                group.forEach(i -> names.addAll(i.names));
                Quantity quantity = group.stream().map(i -> i.quantity).filter(q -> q != null).findFirst().orElse(null);
                String name = truncate(ProductNames.prettify(bestName(names)), 400);
                productRepository.updateMatchedName(target.productId, name, SearchText.key(name),
                        quantity == null ? null : quantity.display());
            }
        }
        for (int i = 0; i < deleted.size(); i += 500) {
            productRepository.deleteAllByIdInBatch(deleted.subList(i, Math.min(deleted.size(), i + 500)));
        }
        productRepository.refreshPriceAggregates();
    }

    static String bestName(List<String> names) {
        return names.stream()
                .max(Comparator.comparingInt(ProductMatchingService::nameQuality))
                .orElse(names.getFirst());
    }

    private static int nameQuality(String name) {
        int letters = (int) name.chars().filter(Character::isLetter).count();
        int abbreviations = (int) name.chars().filter(c -> c == '.').count();
        return letters - 8 * abbreviations;
    }

    private static List<MatchSample> samples(List<List<Item>> groups, Map<Long, Double> scores) {
        List<MatchSample> samples = new ArrayList<>();
        for (List<Item> group : groups) {
            Item first = group.getFirst();
            double min = 1;
            List<String> others = new ArrayList<>();
            for (Item other : group.subList(1, group.size())) {
                min = Math.min(min, scores.getOrDefault(pairKey(first.productId, other.productId), 1.0));
                others.addAll(other.names);
            }
            samples.add(new MatchSample(first.productId, first.names.getFirst(), others, Math.round(min * 1000) / 1000.0));
        }
        samples.sort(Comparator.comparingDouble(MatchSample::score));
        return samples.size() > 300 ? samples.subList(0, 300) : samples;
    }

    private static String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }
}
