package com.aleksandar.marketaggregator.config;

import com.aleksandar.marketaggregator.service.ProductMatchingService;
import com.aleksandar.marketaggregator.util.SearchText;
import com.aleksandar.marketaggregator.util.TextNormalizer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
@Order(20)
public class CatalogMaintenance implements ApplicationRunner {

    private static final String LEGACY_REGEX = "[][}{\\\\|^~@`?]";
    private static final int BATCH = 1000;

    private final JdbcTemplate jdbc;
    private final ProductMatchingService matchingService;

    public CatalogMaintenance(JdbcTemplate jdbc, ProductMatchingService matchingService) {
        this.jdbc = jdbc;
        this.matchingService = matchingService;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            int offers = repair("SELECT id, market_product_name FROM market_products WHERE market_product_name ~ ?",
                    "UPDATE market_products SET market_product_name = ? WHERE id = ?", false);
            int products = repair("SELECT id, name FROM products WHERE NOT name_locked AND name ~ ?",
                    "UPDATE products SET name = ?, search_key = ? WHERE id = ?", true);
            int keys = backfillSearchKeys();
            if (offers + products + keys > 0) {
                log.info("Catalog upkeep: repaired {} market names and {} product names, added {} search keys",
                        offers, products, keys);
            }
            if (offers + products > 0) {
                matchingService.rematch(false);
            }
        } catch (RuntimeException e) {
            log.error("Catalog upkeep failed - the application keeps running", e);
        }
    }

    private int repair(String select, String update, boolean withSearchKey) {
        List<Object[]> changes = new ArrayList<>();
        jdbc.query(select, rs -> {
            String name = rs.getString(2);
            String repaired = TextNormalizer.repairLegacyEncoding(name);
            if (repaired != null && !repaired.isBlank() && !repaired.equals(name)) {
                long id = rs.getLong(1);
                changes.add(withSearchKey
                        ? new Object[]{repaired, SearchText.key(repaired), id}
                        : new Object[]{repaired, id});
            }
        }, LEGACY_REGEX);
        for (int i = 0; i < changes.size(); i += BATCH) {
            jdbc.batchUpdate(update, changes.subList(i, Math.min(changes.size(), i + BATCH)));
        }
        return changes.size();
    }

    private int backfillSearchKeys() {
        List<Object[]> keys = new ArrayList<>();
        jdbc.query("SELECT id, name FROM products WHERE search_key IS NULL",
                rs -> {
                    keys.add(new Object[]{SearchText.key(rs.getString(2)), rs.getLong(1)});
                });
        for (int i = 0; i < keys.size(); i += BATCH) {
            jdbc.batchUpdate("UPDATE products SET search_key = ? WHERE id = ?", keys.subList(i, Math.min(keys.size(), i + BATCH)));
        }
        return keys.size();
    }
}
