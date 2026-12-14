package com.aleksandar.marketaggregator.scraper;

import java.util.List;

public interface MarketScraper {

    String getMarketSlug();

    List<ScrapedProduct> scrapeAll();
}
