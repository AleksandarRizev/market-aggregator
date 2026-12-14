package com.aleksandar.marketaggregator.config;

import com.aleksandar.marketaggregator.model.Category;
import com.aleksandar.marketaggregator.model.Role;
import com.aleksandar.marketaggregator.model.User;
import com.aleksandar.marketaggregator.repository.CategoryRepository;
import com.aleksandar.marketaggregator.repository.MarketProductRepository;
import com.aleksandar.marketaggregator.repository.ScrapeLogRepository;
import com.aleksandar.marketaggregator.repository.UserRepository;
import com.aleksandar.marketaggregator.service.CategoryClassifier;
import com.aleksandar.marketaggregator.service.ScrapeService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Component
public class DataInitializer implements ApplicationRunner {

    private final AppProperties properties;
    private final UserRepository userRepository;
    private final ScrapeLogRepository scrapeLogRepository;
    private final MarketProductRepository marketProductRepository;
    private final CategoryRepository categoryRepository;
    private final CategoryClassifier classifier;
    private final ScrapeService scrapeService;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(AppProperties properties, UserRepository userRepository,
                           ScrapeLogRepository scrapeLogRepository, MarketProductRepository marketProductRepository,
                           CategoryRepository categoryRepository, CategoryClassifier classifier,
                           ScrapeService scrapeService, PasswordEncoder passwordEncoder) {
        this.properties = properties;
        this.userRepository = userRepository;
        this.scrapeLogRepository = scrapeLogRepository;
        this.marketProductRepository = marketProductRepository;
        this.categoryRepository = categoryRepository;
        this.classifier = classifier;
        this.scrapeService = scrapeService;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        int interrupted = scrapeLogRepository.failInterruptedRuns(Instant.now());
        if (interrupted > 0) {
            log.warn("Marked {} interrupted scrape runs as failed", interrupted);
        }
        createAdmin();
        verifyCategoryRules();

        if (properties.scraper().enabled() && properties.scraper().scrapeOnEmptyDatabase()
                && marketProductRepository.count() == 0) {
            log.info("Database has no prices yet - starting the first scrape of all markets in the background");
            scrapeService.triggerAsync("all");
        }
    }

    private void createAdmin() {
        String email = properties.admin().email();
        String password = properties.admin().password();
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            log.info("ADMIN_EMAIL/ADMIN_PASSWORD not set - no administrator account created");
            return;
        }
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(normalized)) {
            return;
        }
        User admin = new User();
        admin.setEmail(normalized);
        admin.setFirstName("Администратор");
        admin.setLastName("PazarMK");
        admin.setPasswordHash(passwordEncoder.encode(password));
        admin.setRole(Role.ADMIN);
        admin.setEmailVerified(true);
        userRepository.save(admin);
        log.info("Created administrator account {}", normalized);
    }

    private void verifyCategoryRules() {
        Set<String> dbSlugs = categoryRepository.findAll().stream().map(Category::getSlug).collect(Collectors.toSet());
        Set<String> missing = new HashSet<>(classifier.getSlugs());
        missing.removeAll(dbSlugs);
        if (!missing.isEmpty()) {
            log.warn("category-rules.txt references unknown categories: {}", missing);
        }
    }
}
