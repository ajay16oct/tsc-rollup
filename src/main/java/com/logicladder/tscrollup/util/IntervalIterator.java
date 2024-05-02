package com.logicladder.tscrollup.util;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;

import org.apache.commons.lang3.tuple.ImmutablePair;

import com.logicladder.tscrollup.model.RollupRunConfiguration;

public class IntervalIterator {

	private LocalDateTime startTime;
	private LocalDateTime endTime;
	RollupRunConfiguration rollupRunConfig;
	
	
	

	@Override
	public String toString() {
		return "IntervalIterator [startTime=" + startTime + ", endTime=" + endTime + ", rollupRunConfig="
				+ rollupRunConfig + "]";
	}

	public IntervalIterator(RollupRunConfiguration rollupRunConfig, LocalDateTime startTime, LocalDateTime endTime) {
		super();
		this.startTime = startTime;
		this.endTime = endTime;
		this.rollupRunConfig = rollupRunConfig;
	}

	public boolean hasNextInterval() {
		if (startTime.isBefore(endTime)) {
			return true;
		}
		return false;
	}

	public ImmutablePair<LocalDateTime, LocalDateTime> getNextInterval() {
		LocalDateTime intervalEndTime = null;
		switch (rollupRunConfig.getIntervalKey().toUpperCase()) {
		case Constants.HOUR_INTERVAL:
			intervalEndTime = startTime.toLocalDate().plusDays(1).atStartOfDay();
			break;
		case Constants.DAY_INTERVAL:
			intervalEndTime = startTime.toLocalDate().plusMonths(1).withDayOfMonth(1).atStartOfDay();
			break;
		case Constants.MONTH_INTERVAL:
			intervalEndTime = startTime.toLocalDate().plusYears(1).withDayOfYear(1).atStartOfDay();
			break;
		case Constants.SHIFT_INTERVAL:
			intervalEndTime = startTime.toLocalDate().plusDays(1).atStartOfDay();
			break;
		case Constants.YEAR_INTERVAL:
			intervalEndTime = startTime.toLocalDate().plusYears(10).withDayOfYear(1).atStartOfDay();
			break;
		default:
			throw new IllegalArgumentException("Invalid interval key: " + rollupRunConfig.getIntervalKey());
		}

		if (intervalEndTime.isAfter(endTime)) {
			intervalEndTime = endTime;
		}

		ImmutablePair<LocalDateTime, LocalDateTime> intervalPair = ImmutablePair.of(startTime, intervalEndTime);
		startTime = intervalEndTime;
		return intervalPair;
	}

}
