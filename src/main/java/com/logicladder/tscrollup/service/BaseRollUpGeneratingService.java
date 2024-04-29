package com.logicladder.tscrollup.service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.logicladder.tscrollup.DAO.RollupRunHistoryDAO;
import com.logicladder.tscrollup.DTO.EntityParameterDataRequest;
import com.logicladder.tscrollup.DTO.RequestParameter;
import com.logicladder.tscrollup.DTO.RollupRunHistoryDTO;
import com.logicladder.tscrollup.model.RollupRunConfiguration;
import com.logicladder.tscrollup.model.RollupRunHistory;
import com.logicladder.tscrollup.util.Constants;

@Service
public abstract class BaseRollUpGeneratingService {

	Logger logger = LoggerFactory.getLogger(getClass());

	@Autowired
	RollupRunHistoryDAO rollupRunHistoryDAO;

	@Autowired
	IsoDateTimeHandler dateTimeHandler;

	@Autowired
	public void setRollupRunHistoryDAO(RollupRunHistoryDAO rollupRunHistoryDAO) {
		this.rollupRunHistoryDAO = rollupRunHistoryDAO;
	}

	public void processRollUpRunConfig(RollupRunConfiguration rollupRunConfiguration, LocalDateTime startTime,
			LocalDateTime endTime) {

	}

	public LocalDateTime truncateTime(LocalDateTime time, RollupRunConfiguration rollupConfig) {
		
		if(time==null)
		{
			return time;
		}
		switch (rollupConfig.getIntervalKey().toUpperCase()) {
		case Constants.HOUR_INTERVAL:
			return time.withMinute(0).withSecond(0);

		case Constants.DAY_INTERVAL:
			return time.withHour(0).withMinute(0).withSecond(0);

		case Constants.MONTH_INTERVAL:
			return time.withDayOfMonth(1).withHour(0).withMinute(0).withSecond(0);

		case Constants.YEAR_INTERVAL:
			return time.withDayOfYear(1).withHour(0).withMinute(0).withSecond(0);

		case Constants.SHIFT_INTERVAL:
			LocalTime sTime = rollupConfig.getShiftData().getStartOn();
			time = time.with(sTime);
			return time;

		default:
			throw new IllegalArgumentException("Invalid rollup interval: " + rollupConfig.getIntervalKey());
		}
	}

	public abstract RollupRunHistoryDTO getStartTimeAndEndTime(RollupRunConfiguration rollupRunConfig,
			LocalDateTime reqStartTime, LocalDateTime reqEndTime);

	public RollupRunHistoryDTO getStartAndEndTimeFromRollupRunHistory(RollupRunConfiguration rollupRunConfig,
			List<RollupRunConfiguration> rollupConfigList) {
		List<RollupRunHistory> runHistoryList = new ArrayList<RollupRunHistory>();

		List<RollupRunHistory> rollupRunHistoryList = rollupRunHistoryDAO.getRollupRunHistory(rollupRunConfig.getId(),
				true, null);

		if (rollupRunHistoryList.isEmpty()) {

			for (RollupRunConfiguration runConfig : rollupConfigList) {
				runHistoryList.addAll(rollupRunHistoryDAO.getRollupRunHistory(runConfig.getId(), false, null));
			}

		} else {
			// rollupRunHistoryList will have only 1 record
			String lastRunAt = String.valueOf(rollupRunHistoryList.get(0).getRunAt());
			for (RollupRunConfiguration matchingConfig : rollupConfigList) {
				runHistoryList
						.addAll(rollupRunHistoryDAO.getRollupRunHistory(matchingConfig.getId(), false, lastRunAt));
			}
		}

		if (!runHistoryList.isEmpty()) {
			LocalDateTime startTime = Collections
					.min(runHistoryList, Comparator.comparing(RollupRunHistory::getGeneratedFrom)).getGeneratedFrom();
			LocalDateTime endTime = Collections
					.max(runHistoryList, Comparator.comparing(RollupRunHistory::getGeneratedUpto)).getGeneratedUpto();

			RollupRunHistoryDTO rollupRunHistoryDTO = new RollupRunHistoryDTO();
			rollupRunHistoryDTO.setRollupRunAt(LocalDateTime.now());
			rollupRunHistoryDTO.setStartTime(truncateTime(startTime, rollupRunConfig));
			rollupRunHistoryDTO.setEndTime(endTime);
			rollupRunHistoryDTO.setRollupRunConfiguration(rollupRunConfig);

			return rollupRunHistoryDTO;
		} else {
			return null;
		}

	}

	public List<EntityParameterDataRequest> prepareEntityRequestsForRollup(RollupRunConfiguration rollupRunConfig,
			LocalDateTime startTime, LocalDateTime endTime) {
		if (rollupRunConfig.getIntervalKey().toUpperCase().equals(Constants.SHIFT_INTERVAL)) {
			LocalTime sTime = rollupRunConfig.getShiftData().getStartOn();
			LocalTime eTime = rollupRunConfig.getShiftData().getEndOn();

			if (sTime != null && eTime != null) {
				startTime = startTime.with(sTime);
				endTime = endTime.with(eTime);
				if (endTime.isBefore(startTime)) {
					endTime = endTime.plusDays(1l);
				}
			} else {
				throw new IllegalArgumentException("Invalid start and end time for shift interval.");
			}
		}

		List<EntityParameterDataRequest> rollupEntityRequestList = new ArrayList<>();
		LocalDateTime currentStartTime = startTime;

		while (currentStartTime.isBefore(endTime)) {
			LocalDateTime currentEndTime = getIntervalEndTime(rollupRunConfig, currentStartTime);
			if (currentEndTime.isAfter(endTime)) {
				currentEndTime = endTime;
			}

			EntityParameterDataRequest rollupEntityRequest = prepareEntityRequestForRollup(rollupRunConfig,
					currentStartTime, currentEndTime);
			rollupEntityRequestList.add(rollupEntityRequest);

			currentStartTime = getNextIntervalStartTime(rollupRunConfig, currentStartTime);
		}

		return rollupEntityRequestList;

	}

	private LocalDateTime getNextIntervalStartTime(RollupRunConfiguration rollupRunConfig, LocalDateTime startTime) {
		LocalDateTime nextStartTime = null;
		switch (rollupRunConfig.getIntervalKey().toUpperCase()) {
		case Constants.HOUR_INTERVAL:
			nextStartTime = startTime.plusDays(1);
			break;

		case Constants.DAY_INTERVAL:
			nextStartTime = startTime.plusMonths(1);
			break;

		case Constants.MONTH_INTERVAL:
			nextStartTime = startTime.plusYears(1);
			break;

		case Constants.YEAR_INTERVAL:
			nextStartTime = startTime.plusYears(10);
			break;

		case Constants.SHIFT_INTERVAL:
			nextStartTime = startTime.plusDays(1);
			break;

		default:
			throw new IllegalArgumentException("Invalid interval key: " + rollupRunConfig.getIntervalKey());
		}

		return nextStartTime;
	}

	private EntityParameterDataRequest prepareEntityRequestForRollup(RollupRunConfiguration rollupRunConfig,
			LocalDateTime startTime, LocalDateTime endTime) {

		EntityParameterDataRequest rollupEntityRequest = new EntityParameterDataRequest();
		List<RequestParameter> rollupParamRequestList = new ArrayList<>();

// 		To Handle List of Entities as expected by Data Service
		List<Long> entityIds = Collections.singletonList(rollupRunConfig.getEntityId());

		RequestParameter rollupParamRequest = new RequestParameter();
		rollupParamRequest.setAggregateMethod(rollupRunConfig.getRollupConfigStd().getAggr());
		rollupParamRequest.setDsAgg(rollupRunConfig.getRollupConfigStd().getAggr());
		rollupParamRequest.setSourceOrLoad(
				rollupRunConfig.getSourceLoad() != null ? rollupRunConfig.getSourceLoad().toLowerCase() : null);
		rollupParamRequest.setParameterName(rollupRunConfig.getParameterStd().getParamMetric());
		rollupParamRequest.setSourceLoadType(Constants.ENTITY_GROUPING);
		rollupParamRequestList.add(rollupParamRequest);

		rollupEntityRequest.setParams(rollupParamRequestList);
		rollupEntityRequest.setEntityIds(entityIds);
		rollupEntityRequest.setGroupAll(true);
		if (Constants.SHIFT_INTERVAL.equals(rollupRunConfig.getIntervalKey().toUpperCase())) {
			rollupEntityRequest.setInterval("all");
		} else {
			rollupEntityRequest.setInterval(rollupRunConfig.getIntervalKey().concat("_1"));
		}
		rollupEntityRequest.setRollupInterval(rollupRunConfig.getRollupIntervalKey());
		rollupEntityRequest.setLayoutId(rollupRunConfig.getLayoutId());
		rollupEntityRequest.setRollUpDataSource(rollupRunConfig.getRollupSrc());
		rollupEntityRequest.setShowImmediateChildOnly(
				rollupRunConfig.getRollupSrc().equalsIgnoreCase(Constants.ROLLUP_SRC_CHILDROLLUP));
		rollupEntityRequest.setStartTime(formatDateAndTime(startTime, rollupRunConfig.getTimezone().getRawOffset()));
		rollupEntityRequest.setEndTime(formatDateAndTime(endTime, rollupRunConfig.getTimezone().getRawOffset()));

		return rollupEntityRequest;
	}

	private String formatDateAndTime(LocalDateTime ldt, String offset) {

		String ISOFormat = dateTimeHandler.convertToLocalDateTimeWithOffset(ldt, offset);

		return ISOFormat;
	}

	private LocalDateTime getIntervalEndTime(RollupRunConfiguration rollupRunConfig, LocalDateTime startTime) {
		LocalDateTime nextStartTime = null;
		switch (rollupRunConfig.getIntervalKey().toUpperCase()) {
		case Constants.HOUR_INTERVAL:
			nextStartTime = startTime.plusDays(1);
			break;

		case Constants.DAY_INTERVAL:
			nextStartTime = startTime.plusMonths(1);
			break;

		case Constants.MONTH_INTERVAL:
			nextStartTime = startTime.plusYears(1);
			break;

		case Constants.YEAR_INTERVAL:
			nextStartTime = startTime.plusYears(10);
			break;

		case Constants.SHIFT_INTERVAL:
			LocalTime duration = rollupRunConfig.getShiftData().getDuration();
			nextStartTime = startTime.plus(Duration.ofHours(duration.getHour()).plusMinutes(duration.getMinute()));
			break;

		default:
			throw new IllegalArgumentException("Invalid interval key: " + rollupRunConfig.getIntervalKey());
		}

		return nextStartTime;
	}

}
