package com.aleksandar.marketaggregator.service;

import com.aleksandar.marketaggregator.model.MarketProduct;
import com.aleksandar.marketaggregator.model.Product;
import com.aleksandar.marketaggregator.repository.MarketProductRepository;
import com.aleksandar.marketaggregator.repository.ProductRepository;
import com.aleksandar.marketaggregator.util.ProductNames;
import com.aleksandar.marketaggregator.util.Quantity;
import com.aleksandar.marketaggregator.util.QuantityParser;
import com.aleksandar.marketaggregator.util.TextNormalizer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

@Service
public class ProductSplitter {

    private final ProductRepository productRepository;
    private final MarketProductRepository marketProductRepository;

    public ProductSplitter(ProductRepository productRepository, MarketProductRepository marketProductRepository) {
        this.productRepository = productRepository;
        this.marketProductRepository = marketProductRepository;
    }

    @Transactional
    public List<Product> split(List<MarketProduct> offers, boolean matchLocked) {
        Set<String> slugs = new HashSet<>(productRepository.findAllSlugs());
        Map<Long, Product> sources = new LinkedHashMap<>();
        List<Product> created = new ArrayList<>();
        for (MarketProduct offer : offers) {
            Product current = offer.getProduct();
            sources.put(current.getId(), current);
            String name = truncate(ProductNames.prettify(offer.getMarketProductName()));
            String base = TextNormalizer.slugify(name, 80);
            String slug = base;
            for (int i = 2; slugs.contains(slug); i++) {
                slug = base + "-" + i;
            }
            slugs.add(slug);

            Product product = new Product();
            product.setName(name);
            product.setSlug(slug);
            product.setQuantity(QuantityParser.parse(offer.getMarketProductName()).map(Quantity::display).orElse(null));
            product.setCategory(current.getCategory());
            product.setCategoryLocked(current.isCategoryLocked());
            product.setBrand(current.getBrand());
            product.setMatchLocked(matchLocked);
            product.setOfferCount(1);
            product.setMinPrice(offer.getCurrentPrice());
            product.setMaxPrice(offer.getCurrentPrice());
            productRepository.save(product);
            offer.setProduct(product);
            created.add(product);
        }
        marketProductRepository.flush();

        for (Product source : sources.values()) {
            List<String> remaining = marketProductRepository.findNamesByProductId(source.getId());
            if (remaining.isEmpty() || source.isNameLocked()) {
                continue;
            }
            source.setName(truncate(ProductNames.prettify(ProductMatchingService.bestName(remaining))));
            source.setQuantity(remaining.stream()
                    .map(QuantityParser::parse)
                    .flatMap(Optional::stream)
                    .map(Quantity::display)
                    .filter(Objects::nonNull)
                    .findFirst()
                    .orElse(null));
        }
        productRepository.flush();
        productRepository.refreshPriceAggregates();
        return created;
    }

    private static String truncate(String value) {
        return value != null && value.length() > 400 ? value.substring(0, 400) : value;
    }
}
