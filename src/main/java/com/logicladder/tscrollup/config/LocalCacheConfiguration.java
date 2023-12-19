package com.logicladder.tscrollup.config;

import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import com.github.benmanes.caffeine.cache.Caffeine;
import com.logicladder.tscrollup.util.Constants;

@Configuration
public class LocalCacheConfiguration {

	Logger logger = LoggerFactory.getLogger(LocalCacheConfiguration.class);
	@Value("${com.ll.rollup.caffineCache.initialCapacity}")
	private int initialCapacity;
	@Value("${com.ll.rollup.caffineCache.maxCapacity}")
	private int maxCapacity;
	@Value("${com.ll.rollup.caffineCache.maxCapacity.in.minutes}")
	private Duration caffineCacheDurationInMinutes;

	@Bean()
	@Primary
	public CacheManager caffeineCacheManager() {
		CaffeineCacheManager cacheManager = new CaffeineCacheManager(Constants.CACHE_DEVICE,
				Constants.CACHE_ENTITY_DEVICE_MAP, Constants.CACHE_ROLLUP_RUN_CONFIGS,
				Constants.CACHE_ROLLUP_CONFIG_STD);
		cacheManager.setCaffeine(Caffeine.newBuilder().initialCapacity(initialCapacity).maximumSize(maxCapacity)
				.expireAfterAccess(caffineCacheDurationInMinutes).expireAfterWrite(caffineCacheDurationInMinutes)
				.recordStats());
		return cacheManager;
	}

}