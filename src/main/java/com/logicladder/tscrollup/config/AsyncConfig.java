package com.logicladder.tscrollup.config;

import java.util.concurrent.Executor;

import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import com.logicladder.tscrollup.exceptionhandler.CustomAsyncExceptionHandler;

@Configuration
@EnableAsync
public class AsyncConfig implements AsyncConfigurer {

	@Value("${com.ll.rollUpThread.corePoolSize}")
	private String corePoolSize;

	@Value("${com.ll.rollUpThread.MaxPoolSize}")
	private String maxPoolSize;

	@Value("${com.ll.rollUpThread.QueueCapacity}")
	private String queueCapacity;

	@Override
	@Bean(name = "taskExecutor")
	public Executor getAsyncExecutor() {
		ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
		executor.setCorePoolSize(Integer.valueOf(corePoolSize));
		executor.setMaxPoolSize(Integer.valueOf(maxPoolSize));
		executor.setQueueCapacity(Integer.valueOf(queueCapacity));
		return executor;
	}

	@Override
	public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
		return new CustomAsyncExceptionHandler();
	}
}