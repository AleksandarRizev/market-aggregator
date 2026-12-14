package com.aleksandar.marketaggregator;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "app.scraper.enabled=false",
        "app.scraper.scrape-on-empty-database=false",
        "spring.task.scheduling.pool.size=1"
})
class MarketaggregatorApplicationTests {

	@Test
	void contextLoads() {
	}

}
