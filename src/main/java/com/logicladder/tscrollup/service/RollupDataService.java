package com.logicladder.tscrollup.service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.logicladder.tscrollup.DTO.EntityParameterDataRequest;
import com.logicladder.tscrollup.DTO.RequestParameter;
import com.logicladder.tscrollup.DTO.RollupDataResponseDTO;
import com.logicladder.tscrollup.DTO.RollupDeviceRunHistoryDTO;
import com.logicladder.tscrollup.DTO.RollupRunHistoryDTO;
import com.logicladder.tscrollup.model.DeviceParameterInfo;
import com.logicladder.tscrollup.model.EntityDeviceMapping;
import com.logicladder.tscrollup.model.ParameterLastArrived;
import com.logicladder.tscrollup.model.ParameterLastArrivedPK;
import com.logicladder.tscrollup.model.RollupDeviceRunHistory;
import com.logicladder.tscrollup.model.RollupRunConfiguration;
import com.logicladder.tscrollup.model.RollupRunHistory;
import com.logicladder.tscrollup.repository.EntityDeviceMappingRepository;
import com.logicladder.tscrollup.repository.ParameterLastArrivedRepo;
import com.logicladder.tscrollup.repository.RollupDeviceRunHistoryRepository;
import com.logicladder.tscrollup.repository.RollupRunConfigurationRepository;
import com.logicladder.tscrollup.repository.RollupRunHistoryRepository;
import com.logicladder.tscrollup.util.Constants;

@Service
@Component
public class RollupDataService {

	Logger logger = LoggerFactory.getLogger(RollupDataService.class);

	private final WebClient webClient;

	@Value("${com.ll.dataURI}")
	private String dataURI;

	public RollupDataService(WebClient webClient) {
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

//	@Scheduled(cron = "${cron_value_rollup_service}")
	public void startRollupDataService() {
		processEntityData(null);

	}

	public void processEntityData(Long layoutID) {
		logger.info("Starting rollup data Service");

		Comparator<RollupRunConfiguration> comparator = Comparator
				.comparingInt(RollupRunConfiguration::getIntervalOrder)
				.thenComparingInt(RollupRunConfiguration::getProcessOrder);

		if (layoutID == null) {

			List<RollupRunConfiguration> activeRollupConfigurationList = rollupRunConfigRepo
					.findByStatus(Constants.ACTIVE_STATUS);

			logger.debug("Total active rollup Configurations found : " + activeRollupConfigurationList.size());

			while (!activeRollupConfigurationList.isEmpty()) {
				RollupRunConfiguration rollupRunConfig = activeRollupConfigurationList.get(0);

				List<RollupRunConfiguration> layoutRunConfigList = activeRollupConfigurationList.stream()
						.filter(config -> config.getLayoutId() == rollupRunConfig.getLayoutId())
						.collect(Collectors.toList());

				if (!layoutRunConfigList.isEmpty()) {
					logger.info("Processing rollup for layout ID : " + layoutRunConfigList.get(0).getLayoutId());

					activeRollupConfigurationList.removeAll(layoutRunConfigList);
					Collections.sort(layoutRunConfigList, comparator);
					processrollupRunConfig(layoutRunConfigList);
				}
			}
		}

		if (layoutID != null) {
			List<RollupRunConfiguration> activeLayoutRollupConfigurationList = rollupRunConfigRepo
					.findByLayoutIdAndStatus(layoutID, Constants.ACTIVE_STATUS);
			if (!activeLayoutRollupConfigurationList.isEmpty()) {
				logger.debug(
						"Total active rollup Configurations found : " + activeLayoutRollupConfigurationList.size());
				Collections.sort(activeLayoutRollupConfigurationList, comparator);
				processrollupRunConfig(activeLayoutRollupConfigurationList);

			} else {

				logger.debug("No Active run configurations found for layoutID : " + layoutID);

			}
		}
	}

	private void processrollupRunConfig(List<RollupRunConfiguration> rollupRunConfigList) {
		logger.info("[Rollup] Rollup calculation Started for Layout ID : " + rollupRunConfigList.get(0).getLayoutId());

		for (RollupRunConfiguration rollupRunConfig : rollupRunConfigList) {

//			TODO
//			Temporary Check
//			To be removed later
			if (rollupRunConfig.isShift()) {
				logger.debug("Skipping Shift Rollup calculation for Config ID " + rollupRunConfig.getId());
				continue;
			}

			logger.info(" [Rollup] Calculating rollup for entity ID : " + rollupRunConfig.getEntityId()
					+ "and Rollup Configuration ID : " + rollupRunConfig.getId());

			RollupRunHistoryDTO rollupRunHistoryDTO = getStartAndEndTime(rollupRunConfig, rollupRunConfigList);

			if (rollupRunHistoryDTO.getStartTime() == null || rollupRunHistoryDTO.getEndTime() == null) {
				logger.info("Devices data not updated for Config " + rollupRunConfig.getId());
				continue;
			}

			logger.info("For rollup run Config ID : " + rollupRunConfig.getId() + " StartTime is : "
					+ rollupRunHistoryDTO.getStartTime() + " and EndTime is : " + rollupRunHistoryDTO.getEndTime());

			List<EntityParameterDataRequest> rollupEntityRequestList = prepareEntityRequestsForRollup(rollupRunConfig,
					rollupRunHistoryDTO.getStartTime(), rollupRunHistoryDTO.getEndTime());

			boolean status = getEntityDataAndPostToTSDB(rollupEntityRequestList, rollupRunConfig);

			if (status) {
				handleSuccessfulTSDBPersist(rollupRunConfig, rollupRunHistoryDTO);

			} else {
				logger.error("Error persisting Data on TSDB for entityId" + rollupRunConfig.getEntityId());
				return;

			}

		}
	}

	private boolean getEntityDataAndPostToTSDB(List<EntityParameterDataRequest> rollupEntityRequestList,
			RollupRunConfiguration rollupRunConfig) {

		boolean status = false;

		for (EntityParameterDataRequest rollupEntityRequest : rollupEntityRequestList) {
			List<RollupDataResponseDTO> dataResponseList = getEntityDataForRollup(rollupEntityRequest);

			if (dataResponseList == null) {
				continue;
			}

			if (!dataResponseList.isEmpty()) {

				if (dataResponseList.get(0).getStatus().equalsIgnoreCase(Constants.NODATA)) {
//					Added as data response from data service not received from device creation date hence have to move ahead.

					logger.info("No Data received in response from Data service for entity ID : "
							+ rollupRunConfig.getEntityId() + " for time period : " + rollupEntityRequest.getStartTime()
							+ " : " + rollupEntityRequest.getEndTime());
					status = true;

				} else {
					for (RollupDataResponseDTO dataResponse : dataResponseList) {
						JSONArray preparedDataForTSDB = prepareDataForPostingToTSDB(dataResponse, rollupRunConfig);

						boolean persistToTSDB = tsdbFactory.persistDataToTSDB(preparedDataForTSDB);

						if (persistToTSDB) {
							logger.info("Data posted to TSDB for entity ID : " + rollupRunConfig.getEntityId()
									+ " for startTime " + rollupEntityRequest.getStartTime() + " and EndTime "
									+ rollupEntityRequest.getEndTime());
							status = true;
						} else {
							logger.error("Error persisting Data on TSDB for entityId" + rollupRunConfig.getEntityId());
							return false;
						}
					}

				}

			}
		}
		return status;

	}

	private void handleSuccessfulTSDBPersist(RollupRunConfiguration rollupRunConfig,
			RollupRunHistoryDTO rollupRunHistoryDTO) {
		logger.info("Rollup Data persisted on TSDB for entityId {}", rollupRunConfig.getEntityId());
		saveRollupRunHistory(rollupRunConfig, rollupRunHistoryDTO.getStartTime(), rollupRunHistoryDTO.getEndTime());

		if (rollupRunConfig.getRollupSrc().equalsIgnoreCase(Constants.ROLLUP_SRC_DEVICE)) {
			saveRollupDeviceRunHistory(rollupRunHistoryDTO);
		}
	}

	private void saveRollupDeviceRunHistory(RollupRunHistoryDTO rollupRunHistoryDTO) {
		List<RollupDeviceRunHistoryDTO> rollupDeviceRunHistoryDTOList = rollupRunHistoryDTO.getRollupDeviceRunHistory();

		if (!rollupDeviceRunHistoryDTOList.isEmpty()) {
			List<RollupDeviceRunHistory> rollupDeviceRunHistoryList = rollupDeviceRunHistoryDTOList.stream()
					.map(dto -> {
						RollupDeviceRunHistory rollupDeviceRunHistory = new RollupDeviceRunHistory();

						if (dto.getRollupDeviceRunHistoryId() != null) {
							rollupDeviceRunHistory.setId(dto.getRollupDeviceRunHistoryId());
						} else {
							rollupDeviceRunHistory.setStatus(Constants.ACTIVE_STATUS);
						}
						rollupDeviceRunHistory.setDevice(dto.getDevice());
						rollupDeviceRunHistory
								.setRollupRunConfiguration(rollupRunHistoryDTO.getRollupRunConfiguration());
						rollupDeviceRunHistory.setLastGeneratedFrom(dto.getGeneratedFrom());
						rollupDeviceRunHistory.setLastGeneratedUpto(dto.getGeneratedUpto());
						rollupDeviceRunHistory.setLastDataAt(dto.getParameterLastDataAt());

						return rollupDeviceRunHistory;
					}).collect(Collectors.toList());

			rollupDeviceRunHistoryRepo.saveAll(rollupDeviceRunHistoryList);
			logger.info("Updating Rollup Device Run History for rollup Config ID : "
					+ rollupRunHistoryDTO.getRollupRunConfiguration().getId());
		}
	}

	private LocalDateTime getParameterLastArrived(Long deviceId, Long parameterStdId) {

		ParameterLastArrivedPK id = new ParameterLastArrivedPK();
		id.setDeviceId(deviceId);
		id.setParameterStdId(parameterStdId);
		Optional<ParameterLastArrived> optionalPla = parameterLastArrivedRepo.findById(id);

		return optionalPla.map(ParameterLastArrived::getLastArrivedAt).orElse(null);

	}

	private RollupRunHistoryDTO getStartAndEndTime(RollupRunConfiguration rollupRunConfig,
			List<RollupRunConfiguration> rollupRunConfigList) {

		LocalDateTime startTime = null;
		LocalDateTime endTime = null;

		RollupRunHistoryDTO rollupRunHistoryDTO = new RollupRunHistoryDTO();

		if (rollupRunConfig.getRollupSrc().equalsIgnoreCase(Constants.ROLLUP_SRC_DEVICE)) {
			List<RollupDeviceRunHistoryDTO> rollupDeviceRunHistoryDTOList = generateDeviceRunHistoryDTOList(
					rollupRunConfig);

			if (!rollupDeviceRunHistoryDTOList.isEmpty()) {
				startTime = Collections.min(rollupDeviceRunHistoryDTOList,
						Comparator.comparing(RollupDeviceRunHistoryDTO::getGeneratedFrom)).getGeneratedFrom();
				endTime = Collections.max(rollupDeviceRunHistoryDTOList,
						Comparator.comparing(RollupDeviceRunHistoryDTO::getGeneratedUpto)).getGeneratedUpto();

				setRollupRunHistoryDTOProperties(rollupRunHistoryDTO, rollupRunConfig, rollupDeviceRunHistoryDTOList,
						startTime, endTime);

				return rollupRunHistoryDTO;
			}

		} else if (rollupRunConfig.getRollupSrc().equalsIgnoreCase(Constants.ROLLUP_SRC_ROLLUP)) {

			List<RollupRunConfiguration> matchingConfigList = rollupRunConfigList.stream()
					.filter(config -> config.getEntityId() == rollupRunConfig.getEntityId()
							&& config.getIntervalKey().equalsIgnoreCase(rollupRunConfig.getRollupIntervalKey())
							&& config.getSourceLoad().equals(rollupRunConfig.getSourceLoad())
							&& config.getParameterStd().getId() == rollupRunConfig.getParameterStd().getId())
					.collect(Collectors.toList());

			List<RollupRunHistory> rollupRunHistoryList = matchingConfigList.stream()
					.map(matchingConfig -> rollupRunHistoryRepo
							.findFirstByRollupRunConfig_IdOrderByRunAtDesc(matchingConfig.getId()))
					.collect(Collectors.toList());

			RollupRunHistory rollupRunConfigHistory = rollupRunConfig.getRollupRunHistory().stream()
					.max(Comparator.comparing(RollupRunHistory::getGeneratedUpto)).orElse(null);

			List<RollupRunHistory> filteredRunHistoryList = new ArrayList<>();

			if (rollupRunConfigHistory == null && !rollupRunHistoryList.isEmpty()) {
				filteredRunHistoryList = rollupRunHistoryList;
			} else if (rollupRunConfigHistory != null) {
				filteredRunHistoryList = rollupRunConfig.getRollupRunHistory().stream()
						.filter(history -> history.getRunAt().isAfter(rollupRunConfigHistory.getRunAt()))
						.collect(Collectors.toList());
			}

			if (!filteredRunHistoryList.isEmpty()) {
				startTime = Collections
						.min(filteredRunHistoryList, Comparator.comparing(RollupRunHistory::getGeneratedFrom))
						.getGeneratedFrom();
				endTime = Collections
						.max(filteredRunHistoryList, Comparator.comparing(RollupRunHistory::getGeneratedUpto))
						.getGeneratedUpto();

				rollupRunHistoryDTO.setRollupRunAt(LocalDateTime.now());
				rollupRunHistoryDTO.setStartTime(truncateTime(startTime, rollupRunConfig.getIntervalKey()));
				rollupRunHistoryDTO.setEndTime(endTime);
				rollupRunHistoryDTO.setRollupRunConfiguration(rollupRunConfig);

				return rollupRunHistoryDTO;
			}

		} else if (rollupRunConfig.getRollupSrc().equalsIgnoreCase(Constants.ROLLUP_SRC_CHILDROLLUP)) {
			List<RollupRunConfiguration> childRollupConfigList = rollupRunConfigRepo.findByParentEntityIdAndIntervalKey(
					rollupRunConfig.getEntityId(), rollupRunConfig.getIntervalKey());

			RollupRunHistory runHistory = rollupRunConfig.getRollupRunHistory().stream()
					.max(Comparator.comparing(RollupRunHistory::getGeneratedUpto)).orElse(null);

			List<RollupRunHistory> childRollupRunHistoryList = new ArrayList<>();

			if (runHistory == null) {
				childRollupRunHistoryList = childRollupConfigList.stream()
						.map(childRollupConfig -> rollupRunHistoryRepo
								.findFirstByRollupRunConfig_IdOrderByRunAtDesc(childRollupConfig.getId()))
						.collect(Collectors.toList());
			}

			if (!childRollupRunHistoryList.isEmpty()) {
				List<RollupRunHistory> filteredRunHistoryList = runHistory != null
						? childRollupConfigList.stream().flatMap(config -> config.getRollupRunHistory().stream())
								.filter(history -> history.getRunAt().isAfter(runHistory.getRunAt())).collect(
										Collectors.toList())
						: new ArrayList<>();

				List<RollupRunHistory> relevantRunHistoryList = filteredRunHistoryList.isEmpty()
						? childRollupRunHistoryList
						: filteredRunHistoryList;

				if (!relevantRunHistoryList.isEmpty()) {
					startTime = Collections
							.min(relevantRunHistoryList, Comparator.comparing(RollupRunHistory::getGeneratedFrom))
							.getGeneratedFrom();
					endTime = Collections
							.max(relevantRunHistoryList, Comparator.comparing(RollupRunHistory::getGeneratedUpto))
							.getGeneratedUpto();

					rollupRunHistoryDTO.setRollupRunAt(LocalDateTime.now());
					rollupRunHistoryDTO.setStartTime(truncateTime(startTime, rollupRunConfig.getIntervalKey()));
					rollupRunHistoryDTO.setEndTime(endTime);
					rollupRunHistoryDTO.setRollupRunConfiguration(rollupRunConfig);

					return rollupRunHistoryDTO;
				}
			}
		}
		return rollupRunHistoryDTO;
	}

	private List<RollupDeviceRunHistoryDTO> generateDeviceRunHistoryDTOList(RollupRunConfiguration rollupRunConfig) {
		List<RollupDeviceRunHistoryDTO> rollupDeviceRunHistoryDTOList = new ArrayList<>();
		LocalDateTime lastDataAt;

		List<RollupDeviceRunHistory> deviceRunHistoryList = rollupRunConfig.getRollupDeviceRunHistory();

		if (deviceRunHistoryList.isEmpty()) {
			logger.info("Generating device rollup for entity ID: " + rollupRunConfig.getEntityId()
					+ " for the first time.");

			List<EntityDeviceMapping> entityDeviceMappingList = entityDeviceMapRepo
					.findByEntities_IdAndPropertiesIsNotEmpty(rollupRunConfig.getEntityId());

			for (EntityDeviceMapping entityDeviceMapping : entityDeviceMappingList) {
				Set<DeviceParameterInfo> deviceParameterList = entityDeviceMapping.getDevice().getDeviceParameterList();
				for (DeviceParameterInfo deviceParameter : deviceParameterList) {
					if (isMatchingDeviceParameter(deviceParameter, rollupRunConfig)) {
						lastDataAt = getParameterLastArrived(entityDeviceMapping.getDevice().getId(),
								deviceParameter.getParameterStd().getId());
						if (lastDataAt == null) {
							logger.debug("Parameter data not updated for device ID "
									+ entityDeviceMapping.getDevice().getId() + " and parameter ID "
									+ deviceParameter.getId());
							continue;
						} else {
							RollupDeviceRunHistoryDTO rollupDeviceRunHistoryDTO = createRollupDeviceRunHistoryDTO(
									entityDeviceMapping, deviceParameter, lastDataAt);
							rollupDeviceRunHistoryDTOList.add(rollupDeviceRunHistoryDTO);
						}
					}
				}
			}
		} else if (!deviceRunHistoryList.isEmpty()) {
			for (RollupDeviceRunHistory deviceRunHistory : deviceRunHistoryList) {
				Set<DeviceParameterInfo> deviceParameterList = deviceRunHistory.getDevice().getDeviceParameterList();
				for (DeviceParameterInfo deviceParameter : deviceParameterList) {
					if (isMatchingDeviceParameter(deviceParameter, rollupRunConfig)) {
						lastDataAt = getParameterLastArrived(deviceRunHistory.getDevice().getId(),
								deviceParameter.getParameterStd().getId());
						if (lastDataAt == null) {
							logger.debug(
									"Parameter data not updated for device ID " + deviceRunHistory.getDevice().getId()
											+ " and parameter ID " + deviceParameter.getId());
							continue;
						} else {
							if (lastDataAt.isAfter(deviceRunHistory.getLastDataAt())) {
								RollupDeviceRunHistoryDTO rollupDeviceRunHistoryDTO = updateRollupDeviceRunHistoryDTO(
										deviceRunHistory, deviceParameter, lastDataAt);
								rollupDeviceRunHistoryDTOList.add(rollupDeviceRunHistoryDTO);
							}
						}
					}
				}
			}
		}
		return rollupDeviceRunHistoryDTOList;
	}

	private boolean isMatchingDeviceParameter(DeviceParameterInfo deviceParameter,
			RollupRunConfiguration rollupRunConfig) {
		return deviceParameter.getParameterStd().getId() == rollupRunConfig.getParameterStd().getId()
				&& !deviceParameter.getIsDeleted()
				&& deviceParameter.getStatus().equalsIgnoreCase(Constants.ACTIVE_STATUS);
	}

	private RollupDeviceRunHistoryDTO updateRollupDeviceRunHistoryDTO(RollupDeviceRunHistory deviceRunHistory,
			DeviceParameterInfo deviceParameter, LocalDateTime lastDataAt) {
		RollupDeviceRunHistoryDTO rollupDeviceRunHistoryDTO = new RollupDeviceRunHistoryDTO();
		rollupDeviceRunHistoryDTO.setId(deviceRunHistory.getId());
		rollupDeviceRunHistoryDTO.setDevice(deviceRunHistory.getDevice());
		rollupDeviceRunHistoryDTO.setParameterLastDataAt(lastDataAt);
		rollupDeviceRunHistoryDTO.setGeneratedFrom(deviceRunHistory.getLastGeneratedUpto());
		rollupDeviceRunHistoryDTO.setGeneratedUpto(lastDataAt);
		rollupDeviceRunHistoryDTO.setRollupRunAt(LocalDateTime.now());
		return rollupDeviceRunHistoryDTO;
	}

	private RollupDeviceRunHistoryDTO createRollupDeviceRunHistoryDTO(EntityDeviceMapping entityDeviceMapping,
			DeviceParameterInfo deviceParameter, LocalDateTime lastDataAt) {
		RollupDeviceRunHistoryDTO rollupDeviceRunHistoryDTO = new RollupDeviceRunHistoryDTO();
		rollupDeviceRunHistoryDTO.setDevice(entityDeviceMapping.getDevice());
		rollupDeviceRunHistoryDTO.setParameterLastDataAt(lastDataAt);
		rollupDeviceRunHistoryDTO.setGeneratedFrom(deviceParameter.getCreationDate());
		rollupDeviceRunHistoryDTO.setGeneratedUpto(lastDataAt);
		rollupDeviceRunHistoryDTO.setRollupRunAt(LocalDateTime.now());
		return rollupDeviceRunHistoryDTO;
	}

	private void setRollupRunHistoryDTOProperties(RollupRunHistoryDTO rollupRunHistoryDTO,
			RollupRunConfiguration rollupRunConfig, List<RollupDeviceRunHistoryDTO> rollupDeviceRunHistoryDTOList,
			LocalDateTime startTime, LocalDateTime endTime) {
		rollupRunHistoryDTO.setRollupRunAt(LocalDateTime.now());
		rollupRunHistoryDTO.setStartTime(truncateTime(startTime, rollupRunConfig.getIntervalKey()));
		rollupRunHistoryDTO.setEndTime(endTime);
		rollupRunHistoryDTO.setRollupRunConfiguration(rollupRunConfig);
		rollupRunHistoryDTO.setRollupDeviceRunHistory(rollupDeviceRunHistoryDTOList);
	}

	private LocalDateTime truncateTime(LocalDateTime time, String rollupInterval) {
		switch (rollupInterval.toUpperCase()) {
		case Constants.HOUR_INTERVAL:
			return time.withMinute(0).withSecond(0);

		case Constants.DAY_INTERVAL:
			return time.withHour(0).withMinute(0).withSecond(0);

		case Constants.MONTH_INTERVAL:
			return time.withDayOfMonth(1).withHour(0).withMinute(0).withSecond(0);

		case Constants.YEAR_INTERVAL:
			return time.withDayOfYear(1).withHour(0).withMinute(0).withSecond(0);

		case Constants.SHIFT:
			return time;

		default:
			return time;
		}
	}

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
			LocalDateTime startTime, LocalDateTime endTime) {

		EntityParameterDataRequest rollupEntityRequest = new EntityParameterDataRequest();
		List<RequestParameter> rollupParamRequestList = new ArrayList<>();

// 		To Handle List of Entities as expected by Data Service
		List<Long> entityIds = Collections.singletonList(rollupRunConfig.getEntityId());

		RequestParameter rollupParamRequest = new RequestParameter();
		rollupParamRequest.setAggregateMethod(rollupRunConfig.getRollupConfigStd().getAggr());
		rollupParamRequest.setDsAgg(rollupRunConfig.getRollupConfigStd().getAggr());
		rollupParamRequest.setSourceOrLoad(rollupRunConfig.getSourceLoad().toLowerCase());
		rollupParamRequest.setParameterName(rollupRunConfig.getParameterStd().getParamMetric());
		rollupParamRequest.setSourceLoadType(Constants.ENTITY_GROUPING);
		rollupParamRequestList.add(rollupParamRequest);

		rollupEntityRequest.setParams(rollupParamRequestList);
		rollupEntityRequest.setEntityIds(entityIds);
		rollupEntityRequest.setGroupAll(true);
		rollupEntityRequest.setInterval(rollupRunConfig.getIntervalKey().concat("_1"));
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

	private List<RollupDataResponseDTO> getEntityDataForRollup(EntityParameterDataRequest rollupDatarequestdto) {
		logger.info("Query generated to get value from Data-Service for entity ID : {} is : {}",
				rollupDatarequestdto.getEntityIds(), rollupDatarequestdto.toString());

		try {
			String response = webClient.post().uri(dataURI).contentType(MediaType.APPLICATION_JSON)
					.bodyValue(rollupDatarequestdto).retrieve().bodyToMono(String.class).block();

			if (response != null) {
				logger.info("Received response from data service: {}", response);
				return convertResponseToDTO(response);
			} else {
				logger.error("No response received from data service");
			}
		} catch (Exception e) {
			logger.error("Error in fetching entity values from data service for entity ID : "
					+ rollupDatarequestdto.getEntityIds(), e);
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
			tags.put("sourceLoadType", dataResponse.getSourceLoadType());

			if (rollupRunConfig.getRollupIntervalKey().equalsIgnoreCase(Constants.SHIFT)) {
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
				rollupRunConfiguration.getParameterStd().getParamKey(), rollupRunConfiguration.getIntervalKey(), null);
		return rollupMetric;
	}

	private List<EntityParameterDataRequest> prepareEntityRequestsForRollup(RollupRunConfiguration rollupRunConfig,
			LocalDateTime startTime, LocalDateTime endTime) {
		List<EntityParameterDataRequest> rollupEntityRequestList = new ArrayList<>();

		Duration totalDuration = Duration.between(startTime, endTime);

		Duration interval = null;

		switch (rollupRunConfig.getIntervalKey().toUpperCase()) {

		case Constants.HOUR_INTERVAL:
			if (totalDuration.toDays() > 1) {
				interval = Duration.of(1l, ChronoUnit.DAYS);
			}
			break;

		case Constants.DAY_INTERVAL:
			if (totalDuration.toDays() > 30) {
				interval = Duration.of(1l, ChronoUnit.MONTHS);
			}
			break;

		case Constants.MONTH_INTERVAL:
			if (totalDuration.toDays() > 365) {
				interval = Duration.of(1l, ChronoUnit.YEARS);
			}
			break;

		case Constants.YEAR_INTERVAL:
			if (totalDuration.toDays() > 3650) {
				interval = Duration.of(10l, ChronoUnit.YEARS);
			}
			break;

		default:
			throw new IllegalArgumentException("Invalid interval key: " + rollupRunConfig.getIntervalKey());

		}

		if (interval != null) {

			LocalDateTime currentStartTime = startTime;

			while (currentStartTime.isBefore(endTime)) {
				LocalDateTime currentEndTime = currentStartTime.plus(interval);
				if (currentEndTime.isAfter(endTime)) {
					currentEndTime = endTime;
				}

				EntityParameterDataRequest rollupEntityRequest = prepareEntityRequestForRollup(rollupRunConfig,
						currentStartTime, currentEndTime);
				rollupEntityRequestList.add(rollupEntityRequest);

				currentStartTime = currentEndTime;
			}

			return rollupEntityRequestList;

		} else {
			EntityParameterDataRequest rollupEntityRequest = prepareEntityRequestForRollup(rollupRunConfig, startTime,
					endTime);
			return Collections.singletonList(rollupEntityRequest);
		}
	}

}
