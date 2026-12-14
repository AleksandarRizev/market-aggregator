package com.aleksandar.marketaggregator.scheduler;

import com.aleksandar.marketaggregator.config.AppProperties;
import com.aleksandar.marketaggregator.model.ScrapeTrigger;
import com.aleksandar.marketaggregator.service.AuthService;
import com.aleksandar.marketaggregator.service.ScrapeService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class ScrapeScheduler {

    private final ScrapeService scrapeService;
    private final AuthService authService;
    private final AppProperties properties;

    public ScrapeScheduler(ScrapeService scrapeService, AuthService authService, AppProperties properties) {
        this.scrapeService = scrapeService;
        this.authService = authService;
        this.properties = properties;
    }

    @Scheduled(cron = "${app.scraper.cron:0 0 2 * * *}", zone = "${app.scraper.zone:Europe/Skopje}")
    public void scheduledScrape() {
        if (!properties.scraper().enabled()) {
            log.info("Scheduled scrape skipped - scraper is disabled");
            return;
        }
        scrapeService.scrapeAll(ScrapeTrigger.SCHEDULED);
    }

    @Scheduled(cron = "0 30 3 * * *", zone = "${app.scraper.zone:Europe/Skopje}")
    public void purgeTokens() {
        int removed = authService.purgeExpiredTokens();
        if (removed > 0) {
            log.info("Removed {} expired refresh tokens", removed);
        }
    }
}
