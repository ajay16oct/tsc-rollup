package com.logicladder.tscrollup.service;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import javax.transaction.Transactional;

import org.apache.commons.lang3.tuple.ImmutablePair;
import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.logicladder.tscrollup.DAO.RollupRunConfigurationDAO;
import com.logicladder.tscrollup.DAO.RollupRunHistoryDAO;
import com.logicladder.tscrollup.DTO.EntityParameterDataRequest;
import com.logicladder.tscrollup.DTO.RequestParameter;
import com.logicladder.tscrollup.DTO.RollupDataResponseDTO;
import com.logicladder.tscrollup.DTO.RollupDeviceRunHistoryDTO;
import com.logicladder.tscrollup.DTO.RollupRunHistoryDTO;
import com.logicladder.tscrollup.model.Layout;
import com.logicladder.tscrollup.model.RollupDeviceRunHistory;
import com.logicladder.tscrollup.model.RollupRunConfiguration;
import com.logicladder.tscrollup.model.RollupRunHistory;
import com.logicladder.tscrollup.pojo.LayoutRollupRequest;
import com.logicladder.tscrollup.repository.EntityDeviceMappingRepository;
import com.logicladder.tscrollup.repository.LayoutRepository;
import com.logicladder.tscrollup.repository.ParameterLastArrivedRepo;
import com.logicladder.tscrollup.repository.RollupDeviceRunHistoryRepository;
import com.logicladder.tscrollup.repository.RollupRunConfigurationRepository;
import com.logicladder.tscrollup.repository.RollupRunHistoryRepository;
import com.logicladder.tscrollup.util.Constants;
import com.logicladder.tscrollup.util.IntervalIterator;

@Service
public class LayoutRollupRunnerService {
	Logger logger = LoggerFactory.getLogger(RollupDataService.class);

	private final WebClient webClient;

	@Value("${com.ll.dataURI}")
	private String dataURI;

	public LayoutRollupRunnerService(@Qualifier("dataServiceWebClient") WebClient webClient) {
		this.webClient = webClient;
	}

	@Autowired
	TSDBFactory tsdbFactory;

	@Autowired
	RollupRunConfigurationRepository rollupRunConfigRepo;

	@Autowired
	RollupRunHistoryRepository rollupRunHistoryRepo;

	@Autowired
	RollupDeviceRunHistoryRepository rollupDeviceRunHistoryRepo;

	@Autowired
	EntityDeviceMappingRepository entityDeviceMapRepo;

	@Autowired
	IsoDateTimeHandler dateTimeHandler;

	@Autowired
	ParameterLastArrivedRepo parameterLastArrivedRepo;

	@Autowired
	LayoutRepository layoutRepo;

	@Autowired
	RollupRunConfigurationDAO rollupRunConfigDAO;

	@Autowired
	RollupRunHistoryDAO rollupRunHistoryDAO;

	@Autowired
	RollupGeneratingServiceFactory rollUpGeneratingServiceFactory;

	@Async
	public void generateRollupForLayout(LayoutRollupRequest req) {
		Layout layout = req.getLayout();
		logger.info("Running rollup for layoutId:{}", layout.getId());
		try {
			List<RollupRunConfiguration> rollupRunConfigurationList = rollupRunConfigRepo
					.findByLayoutIdAndStatus(layout.getId(), Constants.ACTIVE_STATUS);
			logger.info("No of Rollup Configurations:{}, layoutId:{}", rollupRunConfigurationList.size(),
					layout.getId());

			if (!rollupRunConfigurationList.isEmpty()) {
				Comparator<RollupRunConfiguration> comparator = Comparator
						.comparingInt(RollupRunConfiguration::getIntervalOrder)
						.thenComparingInt(RollupRunConfiguration::getProcessOrder);
				Collections.sort(rollupRunConfigurationList, comparator);
				for (RollupRunConfiguration rollupRunConfig : rollupRunConfigurationList) {
//					if (rollupRunConfig.getIntervalKey().toUpperCase().equals(Constants.SHIFT_INTERVAL)) {
//						continue;
//					}
					BaseRollUpGeneratingService baseRollUpGeneratingService = rollUpGeneratingServiceFactory
							.getRollUpGeneratingService(rollupRunConfig.getRollupSrc());

					RollupRunHistoryDTO rollupRunHistoryDTO = baseRollUpGeneratingService
							.getStartTimeAndEndTime(rollupRunConfig, req.getReqStartTime(), req.getReqEndTime());

					if (rollupRunHistoryDTO == null) {
						logger.info("Skipping rollupRunConfigId:{}", rollupRunConfig.getId());
					} else {
						logger.info("rollupRunConfigId:{}, startTime:{}, endTime:{}", rollupRunConfig.getId(),
								rollupRunHistoryDTO.getStartTime(), rollupRunHistoryDTO.getEndTime());

						IntervalIterator intervalUtil = new IntervalIterator(rollupRunConfig,
								rollupRunHistoryDTO.getStartTime(), rollupRunHistoryDTO.getEndTime());
						logger.info("interval util {}", intervalUtil);
						while (intervalUtil.hasNextInterval()) {
							ImmutablePair<LocalDateTime, LocalDateTime> startTimeAndEndTime = intervalUtil
									.getNextInterval();
							boolean status = false;
							;
							if (!rollupRunConfig.getIntervalKey().equalsIgnoreCase(Constants.SHIFT_INTERVAL)) {
								EntityParameterDataRequest rollupEntityParameterDataRequest = prepareEntityRequestsForRollup(
										rollupRunConfig, startTimeAndEndTime.getLeft(), startTimeAndEndTime.getRight(),
										null);
								status = getEntityDataAndPostToTSDB(rollupEntityParameterDataRequest, rollupRunConfig,
										layout.getOrgId());
							} else {
								EntityParameterDataRequest rollupEntityParameterDataRequest = prepareEntityRequestsForRollup(
										rollupRunConfig, startTimeAndEndTime.getLeft(), startTimeAndEndTime.getRight(),
										"BAU");
								status = getEntityDataAndPostToTSDB(rollupEntityParameterDataRequest, rollupRunConfig,
										layout.getOrgId());

								rollupEntityParameterDataRequest = prepareEntityRequestsForRollup(rollupRunConfig,
										startTimeAndEndTime.getLeft(), startTimeAndEndTime.getRight(), "NON_BAU");
								status = getEntityDataAndPostToTSDB(rollupEntityParameterDataRequest, rollupRunConfig,
										layout.getOrgId());

							}
							if (status) {
								handleSuccessfulTSDBPersist(rollupRunConfig, startTimeAndEndTime.getLeft(),
										startTimeAndEndTime.getRight(), rollupRunHistoryDTO);

							} else {
								logger.error("Failed rollup for layoutId:{}, entityId:{}",
										rollupRunConfig.getLayoutId(), rollupRunConfig.getEntityId());
								logger.info("Stop further processing for layoutId:{}", rollupRunConfig.getLayoutId());
								return;
							}

						}
					}

				}

//				processRollupRunConfig(rollupRunConfigurationList, req.getReqStartTime(), req.getReqEndTime(),
//						layout.getOrgId());
			}
		} catch (Exception e) {
			logger.error("Failed rollup for layoutId:{}", layout.getId());
			throw e;
		} finally {
			logger.info("Done rollup for layoutId:{}", layout.getId());
		}
	}

	private boolean getEntityDataAndPostToTSDB(EntityParameterDataRequest rollupEntityParameterDataRequest,
			RollupRunConfiguration rollupRunConfig, Long orgId) {
		List<RollupDataResponseDTO> dataResponseList = getEntityDataForRollup(rollupRunConfig,
				rollupEntityParameterDataRequest, orgId);

		if (dataResponseList == null) {
			return false;
		}

		if (!dataResponseList.isEmpty()) {
			for (RollupDataResponseDTO dataResponse : dataResponseList) {
				if (dataResponse.getStatus().equalsIgnoreCase(Constants.NODATA)) {
					logger.info("No data for rollupRunConfigId:{}, entityId:{}, startTime:{}, endTime:{}",
							rollupRunConfig.getId(), rollupRunConfig.getEntityId(),
							rollupEntityParameterDataRequest.getStartTime(),
							rollupEntityParameterDataRequest.getEndTime());
				} else {
					JSONArray preparedDataForTSDB = prepareDataForPostingToTSDB(dataResponse, rollupRunConfig);

					boolean persistToTSDB = tsdbFactory.persistDataToTSDB(preparedDataForTSDB);

					if (persistToTSDB) {
						logger.info(
								"Success - Data post for rollupRunConfigId:{}, entityId:{}, startTime:{}, endTime:{}",
								rollupRunConfig.getId(), rollupRunConfig.getEntityId(),
								rollupEntityParameterDataRequest.getStartTime(),
								rollupEntityParameterDataRequest.getEndTime());
					} else {
						logger.error(
								"Failed - Data post for rollupRunConfigId:{}, entityId:{}, startTime:{}, endTime:{}",
								rollupRunConfig.getId(), rollupRunConfig.getEntityId(),
								rollupEntityParameterDataRequest.getStartTime(),
								rollupEntityParameterDataRequest.getEndTime());
						return false;
					}
				}
			}
		}

		return true;
	}

//
	@Transactional
	private void handleSuccessfulTSDBPersist(RollupRunConfiguration rollupRunConfig, LocalDateTime startTime,
			LocalDateTime endTime, RollupRunHistoryDTO rollupRunHistoryDTO) {
		logger.info("Rollup Data persisted on TSDB for entityId {}", rollupRunConfig.getEntityId());
		saveRollupRunHistory(rollupRunConfig, startTime, endTime);

		if (rollupRunConfig.getRollupSrc().equalsIgnoreCase(Constants.ROLLUP_SRC_DEVICE)) {
			saveRollupDeviceRunHistory(rollupRunConfig, rollupRunHistoryDTO, startTime, endTime);
		}
	}

//
	private void saveRollupDeviceRunHistory(RollupRunConfiguration rollupRunConfig,
			RollupRunHistoryDTO rollupRunHistoryDTO, LocalDateTime startTime, LocalDateTime endTime) {
		List<RollupDeviceRunHistoryDTO> rollupDeviceRunHistoryDTOList = rollupRunHistoryDTO.getRollupDeviceRunHistory();

		if (!rollupDeviceRunHistoryDTOList.isEmpty()) {

			List<RollupDeviceRunHistory> rollUpDeviceRunHistoryList = new ArrayList<>();
			for (RollupDeviceRunHistoryDTO dto : rollupDeviceRunHistoryDTOList) {
				RollupDeviceRunHistory rollupDeviceRunHistory = rollupDeviceRunHistoryRepo
						.findByDeviceIdAndRollupRunConfigurationId(dto.getDevice().getId(), rollupRunConfig.getId());
				if (rollupDeviceRunHistory != null) {
					rollupDeviceRunHistory.setLastGeneratedFrom(startTime);
					rollupDeviceRunHistory.setLastGeneratedUpto(endTime);
					rollupDeviceRunHistory.setLastDataAt(dto.getParameterLastDataAt());
				} else {
					rollupDeviceRunHistory= new RollupDeviceRunHistory();
					rollupDeviceRunHistory.setDevice(dto.getDevice());
					rollupDeviceRunHistory.setRollupRunConfiguration(rollupRunConfig);
					rollupDeviceRunHistory.setLastGeneratedFrom(startTime);
					rollupDeviceRunHistory.setLastGeneratedUpto(endTime);
					rollupDeviceRunHistory.setLastDataAt(dto.getParameterLastDataAt());
					rollupDeviceRunHistory.setStatus(Constants.ACTIVE_STATUS);

				}
				rollUpDeviceRunHistoryList.add(rollupDeviceRunHistory);
			}
			rollupDeviceRunHistoryRepo.saveAll(rollUpDeviceRunHistoryList);
			logger.info("Updating Rollup Device Run History for rollup Config ID : "
					+ rollupRunHistoryDTO.getRollupRunConfiguration().getId());

		}

	}
//
	// TODO handle add/removal of devices
//	private List<RollupDeviceRunHistoryDTO> generateDeviceRunHistoryDTOList(RollupRunConfiguration rollupRunConfig,
//			LocalDateTime reqStartTime, LocalDateTime reqEndTime) {
//		List<RollupDeviceRunHistoryDTO> rollupDeviceRunHistoryDTOList = new ArrayList<>();
//
//		Set<RollupDeviceRunHistory> deviceRunHistoryList = rollupRunConfig.getRollupDeviceRunHistory();
//		Map<Long, RollupDeviceRunHistory> deviceRunHistoryMap = new HashMap<Long, RollupDeviceRunHistory>();
//		for (RollupDeviceRunHistory rollupDeviceRunHistory : deviceRunHistoryList) {
//			deviceRunHistoryMap.put(rollupDeviceRunHistory.getDevice().getId(), rollupDeviceRunHistory);
//		}
//		logger.debug("deviceRunHistoryMap size:{}", deviceRunHistoryMap.size());
//
//		List<EntityDeviceMapping> entityDeviceMappingList = entityDeviceMapRepo
//				.findByEntities_Id(rollupRunConfig.getEntityId());
//		logger.debug("entityDeviceMappingList size:{}", entityDeviceMappingList.size());
//
//		for (EntityDeviceMapping entityDeviceMapping : entityDeviceMappingList) {
//			Set<DeviceParameterInfo> deviceParameterList = entityDeviceMapping.getDevice().getDeviceParameterList();
//			for (DeviceParameterInfo deviceParameter : deviceParameterList) {
//				if (isMatchingDeviceParameter(deviceParameter, rollupRunConfig)) {
//					logger.debug(
//							"matching parameter found for rollupRunConfigId:{}, deviceId:{}"
//									+ "deviceParameterId:{}, parameterStdId:{}",
//							rollupRunConfig.getId(), entityDeviceMapping.getDevice().getId(), deviceParameter.getId(),
//							rollupRunConfig.getParameterStd().getId());
//					LocalDateTime lastDataAt = getParameterLastArrived(entityDeviceMapping.getDevice(),
//							deviceParameter.getParameterStd());
//
//					logger.debug("deviceId:{},  deviceParameterId:{}, lastDataAt:{} ",
//							entityDeviceMapping.getDevice().getId(), deviceParameter.getId(), lastDataAt);
//					if (lastDataAt != null) {
//						LocalDateTime startTime = deviceParameter.getCreationDate();
//						if (reqStartTime != null && reqEndTime != null) {
//							if (startTime.isBefore(reqStartTime)) {
//								logger.debug(
//										"Overriding startTime as it is before reqStartTime, startTime:{}, reqStartTime:{}",
//										startTime, reqStartTime);
//								startTime = reqStartTime;
//							}
//
//							if (lastDataAt.isAfter(reqEndTime)) {
//								logger.debug(
//										"Overriding lastDataAt as it is after reqEndTime, lastDataAt:{}, reqEndTime:{}",
//										lastDataAt, reqEndTime);
//								lastDataAt = reqEndTime;
//							}
//						}
//
//						RollupDeviceRunHistory deviceRunHistory = deviceRunHistoryMap
//								.get(entityDeviceMapping.getDevice().getId());
//						if (deviceRunHistory == null) {
//							if (reqStartTime == null || reqEndTime == null
//									|| reqEndTime.isAfter(deviceParameter.getCreationDate())) {
//								logger.debug(
//										"Creating rollupDeviceRunHistoryDTO reqEndTime:{}, "
//												+ "deviceParameter creationDate:{}",
//										reqEndTime, deviceParameter.getCreationDate());
//								RollupDeviceRunHistoryDTO rollupDeviceRunHistoryDTO = createRollupDeviceRunHistoryDTO(
//										entityDeviceMapping, deviceParameter, startTime, lastDataAt);
//								rollupDeviceRunHistoryDTOList.add(rollupDeviceRunHistoryDTO);
//							} else {
//								logger.debug(
//										"Not creating rollupDeviceRunHistoryDTO as reqEndTime:{} is after "
//												+ "deviceParameter creationDate:{}",
//										reqEndTime, deviceParameter.getCreationDate());
//							}
//						} else {
//							if (lastDataAt.isAfter(deviceRunHistory.getLastDataAt())) {
//								logger.debug("Run rollup as lastDataAt:{} is after deviceRunHistory.getLastDataAt:{}",
//										lastDataAt, deviceRunHistory.getLastDataAt());
//								RollupDeviceRunHistoryDTO rollupDeviceRunHistoryDTO = updateRollupDeviceRunHistoryDTO(
//										deviceRunHistory, deviceParameter, lastDataAt);
//								rollupDeviceRunHistoryDTOList.add(rollupDeviceRunHistoryDTO);
//							} else {
//								logger.debug(
//										"Skipping rollup as lastDataAt:{} is not after deviceRunHistory.getLastDataAt:{}",
//										lastDataAt, deviceRunHistory.getLastDataAt());
//							}
//						}
//					}
//				}
//			}
//		}
//
//		return rollupDeviceRunHistoryDTOList;
//	}
//

//
//

//
//	private LocalDateTime truncateTime(LocalDateTime time, RollupRunConfiguration rollupConfig) {
//		switch (rollupConfig.getIntervalKey().toUpperCase()) {
//		case Constants.HOUR_INTERVAL:
//			return time.withMinute(0).withSecond(0);
//
//		case Constants.DAY_INTERVAL:
//			return time.withHour(0).withMinute(0).withSecond(0);
//
//		case Constants.MONTH_INTERVAL:
//			return time.withDayOfMonth(1).withHour(0).withMinute(0).withSecond(0);
//
//		case Constants.YEAR_INTERVAL:
//			return time.withDayOfYear(1).withHour(0).withMinute(0).withSecond(0);
//
//		case Constants.SHIFT_INTERVAL:
//			LocalTime sTime = rollupConfig.getShiftData().getStartOn();
//			time = time.with(sTime);
//			return time;
//
//		default:
//			throw new IllegalArgumentException("Invalid rollup interval: " + rollupConfig.getIntervalKey());
//		}
//	}
//
	private void saveRollupRunHistory(RollupRunConfiguration rollupRunConfig, LocalDateTime startTime,
			LocalDateTime endTime) {
		RollupRunHistory rollupRunHistory = new RollupRunHistory();

		rollupRunHistory.setRollupRunConfig(rollupRunConfig);
		rollupRunHistory.setGeneratedFrom(startTime);
		rollupRunHistory.setGeneratedUpto(endTime);
		rollupRunHistory.setRunAt(LocalDateTime.now());

		rollupRunHistoryRepo.save(rollupRunHistory);
		logger.info("Rollup Data persisted on TSDB for entityId {}", rollupRunConfig.getEntityId());
	}

	private EntityParameterDataRequest prepareEntityRequestForRollup(RollupRunConfiguration rollupRunConfig,
			LocalDateTime startTime, LocalDateTime endTime, String shiftKey) {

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
			rollupEntityRequest.setInterval("hour_1");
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
		rollupEntityRequest.setShiftKey(shiftKey);
		return rollupEntityRequest;
	}

	private String formatDateAndTime(LocalDateTime ldt, String offset) {

		String ISOFormat = dateTimeHandler.convertToLocalDateTimeWithOffset(ldt, offset);

		return ISOFormat;
	}

	private List<RollupDataResponseDTO> getEntityDataForRollup(RollupRunConfiguration rollupRunConfig,
			EntityParameterDataRequest rollupDataRequestDTO, Long orgId) {
		logger.info("rollupDataRequestDTO for rollupRunConfigId:{}, entityId:{}, rollupDataRequestDTO:{}",
				rollupRunConfig.getId(), rollupDataRequestDTO.getEntityIds(), rollupDataRequestDTO.toString());

		try {
			String response = webClient.post().uri(dataURI, orgId).contentType(MediaType.APPLICATION_JSON)
					.bodyValue(rollupDataRequestDTO).retrieve().bodyToMono(String.class).block();

			if (response != null) {
				logger.info("Received response from data service: {}", response);
				return convertResponseToDTO(response);
			} else {
				logger.error("No response received from data service");
			}
		} catch (Exception e) {
			logger.error("Error in fetching entity values from data service for entity ID : "
					+ rollupDataRequestDTO.getEntityIds(), e);
		}

		return null;
	}

	private List<RollupDataResponseDTO> convertResponseToDTO(String response) throws JsonProcessingException {
		try {
			ObjectMapper objectMapper = new ObjectMapper();
			return objectMapper.readValue(response, new TypeReference<List<RollupDataResponseDTO>>() {
			});
		} catch (JsonProcessingException e) {
			logger.error("Error parsing JSON response", e);
			return null;
		}

	}

//
	private JSONArray prepareDataForPostingToTSDB(RollupDataResponseDTO dataResponse,
			RollupRunConfiguration rollupRunConfig) {
		logger.debug("Preparing Rollup data to post on TSDB : {}", dataResponse);
		JSONArray jsonArray = new JSONArray();

		List<Map<String, String>> dataPoints = dataResponse.getData();
		JSONObject tags = new JSONObject();

		String rollupMetric = generateTSDBMetric(rollupRunConfig);

		for (Map<String, String> dataPoint : dataPoints) {
			JSONObject jsonObject = new JSONObject();

			String timestamp = dataPoint.get("date");
			String value = dataPoint.get("value");

			jsonObject.put("stdParam", dataResponse.getParamName());
			jsonObject.put("timestamp", dateTimeHandler.convertToEpochMillis(timestamp));
			jsonObject.put("value", value);

			tags.put("entityId", String.valueOf(dataResponse.getEntityID()));
			tags.put("source_or_load", dataResponse.getSourceOrLoad());
			tags.put("sourceLoadType", dataResponse.getSourceLoadType().replace(" ", "_"));

			if (rollupRunConfig.getRollupIntervalKey().equalsIgnoreCase(Constants.SHIFT_INTERVAL)) {
				rollupMetric = rollupMetric.concat("." + rollupRunConfig.getRollupIntervalKey());
				tags.put("shift", rollupRunConfig.getRollupIntervalKey());
			}

			jsonObject.put("metric", rollupMetric);
			jsonObject.put("tags", tags);
			jsonArray.put(jsonObject);

		}
		logger.info("Prepared Rollup Data to be posted on TSDB: {}", jsonArray);
		return jsonArray;
	}

	private String generateTSDBMetric(RollupRunConfiguration rollupRunConfiguration) {
		String rollupMetric = TSDBFactory.generateTSDBMetric(rollupRunConfiguration.getOrgId(),
				rollupRunConfiguration.getParameterStd().getParamKey(), rollupRunConfiguration.getIntervalKey());
		return rollupMetric;
	}

//
	private EntityParameterDataRequest prepareEntityRequestsForRollup(RollupRunConfiguration rollupRunConfig,
			LocalDateTime startTime, LocalDateTime endTime, String shiftKey) {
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

		return prepareEntityRequestForRollup(rollupRunConfig, startTime, endTime, shiftKey);

	}

//
}
