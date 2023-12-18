package com.logicladder.tscrollup.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

@Configuration
public class WebClientConfig {

	@Bean
	public WebClient webClient() {

		String dataServiceHost = System.getProperty("SERVICE_TSC_DATA_SERVICE_API_SERVICE_HOST");
		String dataServicePort = System.getProperty("SERVICE_TSC_DATA_SERVICE_API_SERVICE_PORT");

		if (dataServiceHost == null) {
			dataServiceHost = System.getenv("SERVICE_TSC_DATA_SERVICE_API_SERVICE_HOST");
		}
		if (dataServicePort == null) {
			dataServicePort = System.getenv("SERVICE_TSC_DATA_SERVICE_API_SERVICE_PORT");
		}

		return WebClient.builder().baseUrl("http://" + dataServiceHost + ":" + dataServicePort).build();

	}

}