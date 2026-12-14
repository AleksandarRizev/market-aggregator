package com.aleksandar.marketaggregator.repository;

import com.aleksandar.marketaggregator.model.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Map;

public interface ProductSearchRepository {

    Page<Product> search(ProductFilter filter, Pageable pageable);

    Map<String, Long> countPerMarket(ProductFilter filter);
}
