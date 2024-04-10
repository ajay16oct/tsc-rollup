package com.logicladder.tscrollup.config;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.ExchangeStrategies;
import org.springframework.web.reactive.function.client.WebClient;

import reactor.netty.http.client.HttpClient;
import reactor.netty.resources.ConnectionProvider;

@Configuration
public class TSDBConfig {
	@Bean(name = "tsdbWebClient")
	public WebClient webClient(@Value("${com.ll.tsdbURL}") String tsdbURL) {
		ConnectionProvider provider = ConnectionProvider.builder("fixed").maxConnections(500)
				.maxIdleTime(Duration.ofSeconds(5 * 60)).pendingAcquireTimeout(Duration.ofSeconds(60))
				.evictInBackground(Duration.ofSeconds(120)).build();
		return WebClient.builder().clientConnector(new ReactorClientHttpConnector(HttpClient.create(provider)))
				.baseUrl(tsdbURL).exchangeStrategies(ExchangeStrategies.builder()
						.codecs(codecs -> codecs.defaultCodecs().maxInMemorySize(50 * 1000 * 1024)).build())
				.build();
	}

}
