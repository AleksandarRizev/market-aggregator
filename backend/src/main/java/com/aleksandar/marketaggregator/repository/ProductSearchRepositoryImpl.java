package com.aleksandar.marketaggregator.repository;

import com.aleksandar.marketaggregator.model.Market;
import com.aleksandar.marketaggregator.model.MarketProduct;
import com.aleksandar.marketaggregator.model.Product;
import com.aleksandar.marketaggregator.util.SearchText;
import com.aleksandar.marketaggregator.util.TextNormalizer;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class ProductSearchRepositoryImpl implements ProductSearchRepository {

    @PersistenceContext
    private EntityManager em;

    @Override
    public Page<Product> search(ProductFilter filter, Pageable pageable) {
        CriteriaBuilder cb = em.getCriteriaBuilder();

        CriteriaQuery<Product> query = cb.createQuery(Product.class);
        Root<Product> root = query.from(Product.class);
        root.fetch("category", JoinType.LEFT);
        query.select(root)
                .where(buildPredicates(filter, cb, query, root).toArray(Predicate[]::new))
                .orderBy(buildOrder(filter, cb, root));

        List<Product> content = em.createQuery(query)
                .setFirstResult((int) pageable.getOffset())
                .setMaxResults(pageable.getPageSize())
                .getResultList();

        long total;
        if (pageable.getOffset() == 0 && content.size() < pageable.getPageSize()) {
            total = content.size();
        } else {
            CriteriaQuery<Long> countQuery = cb.createQuery(Long.class);
            Root<Product> countRoot = countQuery.from(Product.class);
            countQuery.select(cb.count(countRoot))
                    .where(buildPredicates(filter, cb, countQuery, countRoot).toArray(Predicate[]::new));
            total = em.createQuery(countQuery).getSingleResult();
        }
        return new PageImpl<>(content, pageable, total);
    }

    @Override
    public Map<String, Long> countPerMarket(ProductFilter filter) {
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Object[]> query = cb.createQuery(Object[].class);
        Root<MarketProduct> offer = query.from(MarketProduct.class);
        Join<MarketProduct, Product> product = offer.join("product");
        Join<MarketProduct, Market> market = offer.join("market");

        List<Predicate> predicates = buildPredicates(filter.withoutMarkets(), cb, query, product);
        predicates.add(cb.isTrue(offer.get("available")));
        if (filter.onlyPromotions()) {
            predicates.add(cb.isNotNull(offer.get("discountPercent")));
        }
        query.multiselect(market.get("slug"), cb.countDistinct(product))
                .where(predicates.toArray(Predicate[]::new))
                .groupBy(market.get("slug"));

        Map<String, Long> counts = new LinkedHashMap<>();
        for (Object[] row : em.createQuery(query).getResultList()) {
            counts.put((String) row[0], (Long) row[1]);
        }
        return counts;
    }

    private List<Predicate> buildPredicates(ProductFilter filter, CriteriaBuilder cb,
                                            CriteriaQuery<?> query, From<?, Product> root) {
        List<Predicate> predicates = new ArrayList<>();
        predicates.add(cb.greaterThanOrEqualTo(root.get("offerCount"), filter.minMarkets()));

        if (!filter.categoryIds().isEmpty()) {
            predicates.add(root.get("category").get("id").in(filter.categoryIds()));
        }
        if (filter.minPrice() != null) {
            predicates.add(cb.greaterThanOrEqualTo(root.get("minPrice"), filter.minPrice()));
        }
        if (filter.maxPrice() != null) {
            predicates.add(cb.lessThanOrEqualTo(root.get("minPrice"), filter.maxPrice()));
        }

        if (!filter.marketSlugs().isEmpty() || filter.onlyPromotions()) {
            Subquery<Long> offers = query.subquery(Long.class);
            Root<MarketProduct> mp = offers.from(MarketProduct.class);
            List<Predicate> offerPredicates = new ArrayList<>();
            offerPredicates.add(cb.equal(mp.get("product"), root));
            offerPredicates.add(cb.isTrue(mp.get("available")));
            if (!filter.marketSlugs().isEmpty()) {
                offerPredicates.add(mp.get("market").get("slug").in(filter.marketSlugs()));
            }
            if (filter.onlyPromotions()) {
                offerPredicates.add(cb.isNotNull(mp.get("discountPercent")));
            }
            offers.select(mp.get("id")).where(offerPredicates.toArray(Predicate[]::new));
            predicates.add(cb.exists(offers));
        }

        if (filter.hasSearch()) {
            Expression<String> name = cb.lower(root.get("name"));
            Expression<String> searchKey = root.get("searchKey");
            for (String word : searchWords(filter.search())) {
                List<Predicate> variants = new ArrayList<>();
                for (String variant : wordVariants(word)) {
                    variants.add(cb.like(name, "%" + escapeLike(variant) + "%", '\\'));
                }
                List<String> folded = SearchText.tokens(word);
                if (!folded.isEmpty()) {
                    variants.add(cb.and(folded.stream()
                            .map(token -> cb.like(searchKey, "%" + escapeLike(token) + "%", '\\'))
                            .toArray(Predicate[]::new)));
                }
                predicates.add(cb.or(variants.toArray(Predicate[]::new)));
            }
        }
        return predicates;
    }

    private List<Order> buildOrder(ProductFilter filter, CriteriaBuilder cb, Root<Product> root) {
        List<Order> orders = new ArrayList<>();
        ProductSort sort = filter.sort();
        if (sort == ProductSort.RELEVANCE && !filter.hasSearch()) {
            sort = ProductSort.POPULAR;
        }
        switch (sort) {
            case RELEVANCE -> {
                Expression<Double> byName = cb.function("similarity", Double.class,
                        cb.lower(root.get("name")), cb.literal(filter.search().trim().toLowerCase(Locale.ROOT)));
                Expression<Double> byKey = cb.function("similarity", Double.class,
                        cb.coalesce(root.<String>get("searchKey"), ""), cb.literal(SearchText.key(filter.search())));
                orders.add(cb.desc(cb.function("greatest", Double.class, byName, byKey)));
                orders.add(cb.desc(root.get("offerCount")));
            }
            case PRICE_ASC -> orders.add(cb.asc(root.get("minPrice")));
            case PRICE_DESC -> orders.add(cb.desc(root.get("minPrice")));
            case NAME_ASC -> orders.add(cb.asc(root.get("name")));
            case SAVINGS_DESC -> orders.add(cb.desc(root.get("savings"), Nulls.LAST));
            case DISCOUNT_DESC -> orders.add(cb.desc(root.get("maxDiscount"), Nulls.LAST));
            case NEWEST -> orders.add(cb.desc(root.get("createdAt")));
            case POPULAR -> {
                orders.add(cb.desc(root.get("offerCount")));
                orders.add(cb.desc(root.get("savings"), Nulls.LAST));
            }
        }
        orders.add(cb.asc(root.get("id")));
        return orders;
    }

    private static List<String> searchWords(String search) {
        List<String> words = new ArrayList<>();
        for (String word : search.toLowerCase(Locale.ROOT).split("[\\s,;]+")) {
            if (!word.isBlank()) {
                words.add(word);
            }
        }
        return words.size() > 8 ? words.subList(0, 8) : words;
    }

    private static Set<String> wordVariants(String word) {
        Set<String> variants = new LinkedHashSet<>();
        variants.add(word);
        variants.add(TextNormalizer.latinToCyrillic(word).toLowerCase(Locale.ROOT));
        return variants;
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
