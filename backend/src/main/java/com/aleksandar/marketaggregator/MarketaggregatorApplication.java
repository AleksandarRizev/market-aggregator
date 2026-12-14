package com.aleksandar.marketaggregator;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class MarketaggregatorApplication {

	public static void main(String[] args) {
		SpringApplication.run(MarketaggregatorApplication.class, args);
	}

}
