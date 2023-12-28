package com.logicladder.tscrollup.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import javax.transaction.Transactional;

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
import com.logicladder.tscrollup.DTO.RollupDataResponseDTO;
import com.logicladder.tscrollup.DTO.RollupDeviceRunHistoryDTO;
import com.logicladder.tscrollup.DTO.EntityParameterDataRequest;
import com.logicladder.tscrollup.DTO.RequestParameter;
import com.logicladder.tscrollup.DTO.RollupRunHistoryDTO;
import com.logicladder.tscrollup.model.DeviceParameterInfo;
import com.logicladder.tscrollup.model.EntityDeviceMapping;
import com.logicladder.tscrollup.model.RollupDeviceRunHistory;
import com.logicladder.tscrollup.model.RollupRunConfiguration;
import com.logicladder.tscrollup.model.RollupRunHistory;
import com.logicladder.tscrollup.repository.EntityDeviceMappingRepository;
import com.logicladder.tscrollup.repository.RollupDeviceRunHistoryRepository;
import com.logicladder.tscrollup.repository.RollupRunConfigurationRepository;
import com.logicladder.tscrollup.repository.RollupRunHistoryRepository;
import com.logicladder.tscrollup.util.Constants;
import com.logicladder.tscrollup.util.IsoDateTimeHandler;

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

//	@Scheduled(cron = "${cron_value_rollup_service}")
	public void startRollupDataService() {
		processEntityData(null);

	}

	public void processEntityData(Long layuotID) {

		logger.info("Starting rollup Service");

		if (layuotID == null) {

			List<RollupRunConfiguration> activeRollupConfigurationList = rollupRunConfigRepo
					.findByStatusOrderByOrderAsc(Constants.ACTIVE_STATUS);

			logger.debug("Total active rollup Configurations found : " + activeRollupConfigurationList.size());

			while (!activeRollupConfigurationList.isEmpty()) {
				RollupRunConfiguration rollupRunConfig = activeRollupConfigurationList.get(0);

				List<RollupRunConfiguration> layoutRunConfigList = activeRollupConfigurationList.stream()
						.filter(config -> config.getLayoutId() == rollupRunConfig.getLayoutId())
						.collect(Collectors.toList());

				logger.info("Processing rollup for layout ID : " + layoutRunConfigList.get(0).getLayoutId());

				if (!layoutRunConfigList.isEmpty()) {
					activeRollupConfigurationList.removeAll(layoutRunConfigList);

					processrollupRunConfig(layoutRunConfigList);
				}

			}
		}
		if (layuotID != null) {
			List<RollupRunConfiguration> activeLayoutRollupConfigurationList = rollupRunConfigRepo
					.findByLayoutIdAndStatusOrderByOrderAsc(layuotID, Constants.ACTIVE_STATUS);

			processrollupRunConfig(activeLayoutRollupConfigurationList);
		}
	}

	@Transactional
	private void processrollupRunConfig(List<RollupRunConfiguration> rollupRunConfigList) {

		logger.info("Calculating rollup for Layout ID : " + rollupRunConfigList.get(0).getLayoutId());

		for (RollupRunConfiguration rollupRunConfig : rollupRunConfigList) {

			logger.info("Calculating rollup for entity ID : " + rollupRunConfig.getEntityId());

			RollupRunHistoryDTO rollupRunHistoryDTO = getStartAndEndTime(rollupRunConfig, rollupRunConfigList);

			logger.info("For rollup run Config ID : " + rollupRunConfig.getId() + " Start Time is : "
					+ rollupRunHistoryDTO.getStartTime() + " and End Time is : " + rollupRunHistoryDTO.getEndTime());

			EntityParameterDataRequest rollupEntityRequest = prepareEntityRequestForRollup(rollupRunConfig,
					rollupRunHistoryDTO.getStartTime(), rollupRunHistoryDTO.getEndTime());

			List<RollupDataResponseDTO> dataResponse = getEntityDataForRollup(rollupEntityRequest);

			if (dataResponse != null) {
				JSONArray preparedDataForTSDB = prepareDataForPostingToTSDB(dataResponse, rollupRunConfig);

				boolean persistToTSDB = tsdbFactory.persistDataToTSDB(preparedDataForTSDB);

				if (persistToTSDB) {
					logger.info("Rollup Data persited on TSDB for entityId" + rollupRunConfig.getEntityId());
					saveRollupRunHistory(rollupRunConfig, rollupRunHistoryDTO.getStartTime(),
							rollupRunHistoryDTO.getEndTime());
					if (rollupRunConfig.getRollupSrc().equalsIgnoreCase(Constants.ROLLUP_SRC_DEVICE)) {
						saveRollupDeviceRunHistory(rollupRunHistoryDTO);
					}

				} else {
					logger.error("Error persisting Data on TSDB for entityId" + rollupRunConfig.getEntityId());
				}

			} else {
				logger.error("Error in fetching response from Data service for entity ID : "
						+ rollupRunConfig.getEntityId());
			}

		}
	}

	private void saveRollupDeviceRunHistory(RollupRunHistoryDTO rollupRunHistoryDTO) {
		List<RollupDeviceRunHistoryDTO> rollupDeviceRunHistoryDTOList = rollupRunHistoryDTO.getRollupDeviceRunHistory();
		List<RollupDeviceRunHistory> rollupDeviceRunHistoryList = new ArrayList<>();

		if (!rollupDeviceRunHistoryDTOList.isEmpty()) {
			for (RollupDeviceRunHistoryDTO rollupDeviceRunHistoryDTO : rollupDeviceRunHistoryDTOList) {
				RollupDeviceRunHistory rollupDeviceRunHistory = new RollupDeviceRunHistory();

				if (rollupDeviceRunHistoryDTO.getRollupDeviceRunHistoryId() != null) {
					rollupDeviceRunHistory.setId(rollupDeviceRunHistoryDTO.getRollupDeviceRunHistoryId());
					rollupDeviceRunHistory.setDevice(rollupDeviceRunHistoryDTO.getDevice());
					rollupDeviceRunHistory.setRollupRunConfiguration(rollupRunHistoryDTO.getRollupRunConfiguration());
					rollupDeviceRunHistory.setStatus(Constants.ACTIVE_STATUS);
				}
				rollupDeviceRunHistory.setLastGeneratedFrom(rollupDeviceRunHistoryDTO.getGeneratedFrom());
				rollupDeviceRunHistory.setLastGeneratedUpto(rollupDeviceRunHistoryDTO.getGeneratedUpto());
				rollupDeviceRunHistory.setLastDataAt(rollupDeviceRunHistoryDTO.getParameterLastDataAt());

				rollupDeviceRunHistoryList.add(rollupDeviceRunHistory);
			}
			rollupDeviceRunHistoryRepo.saveAll(rollupDeviceRunHistoryList);
			logger.info("Updating Rollup Device Run History for rollup Config ID : "
					+ rollupRunHistoryDTO.getRollupRunConfiguration().getId());
		}

	}

	private RollupRunHistoryDTO getStartAndEndTime(RollupRunConfiguration rollupRunConfig,
			List<RollupRunConfiguration> rollupRunConfigList) {

		LocalDateTime startTime = null;
		LocalDateTime endTime = null;

		RollupRunHistoryDTO rollupRunHistoryDTO = new RollupRunHistoryDTO();

		if (rollupRunConfig.getRollupSrc().equalsIgnoreCase(Constants.ROLLUP_SRC_DEVICE)) {
			List<RollupDeviceRunHistoryDTO> rollupDeviceRunHistoryDTOList = new ArrayList<>();

			List<RollupDeviceRunHistory> deviceRunHistoryList = rollupRunConfig.getRollupDeviceRunHistory();

			if (deviceRunHistoryList.isEmpty()) {

				logger.info("Generating device rollup for entity ID : " + rollupRunConfig.getEntityId()
						+ " for first time.");

				List<EntityDeviceMapping> entityDeviceMappingList = entityDeviceMapRepo
						.findByEntities_IdAndPropertiesIsNotEmpty(rollupRunConfig.getEntityId());

				for (EntityDeviceMapping entityDeviceMapping : entityDeviceMappingList) {
					Set<DeviceParameterInfo> deviceParameterList = entityDeviceMapping.getDevice()
							.getDeviceParameterList();
					for (DeviceParameterInfo deviceParameter : deviceParameterList) {
						if (deviceParameter.getParameterStd().getId() == rollupRunConfig.getParameterStd().getId()
								&& !deviceParameter.getIsDeleted()
								&& deviceParameter.getStatus().equalsIgnoreCase(Constants.ACTIVE_STATUS)) {
							RollupDeviceRunHistoryDTO rollupDeviceRunHistoryDTO = new RollupDeviceRunHistoryDTO();

							rollupDeviceRunHistoryDTO.setDevice(entityDeviceMapping.getDevice());
							rollupDeviceRunHistoryDTO.setParameterLastDataAt(deviceParameter.getCreationDate());
							rollupDeviceRunHistoryDTO.setGeneratedFrom(
									truncateTime(deviceParameter.getCreationDate(), rollupRunConfig.getIntervalKey()));
							rollupDeviceRunHistoryDTO
									.setGeneratedUpto(deviceParameter.getParameterLastArrived().getLastArrivedAt());
							rollupDeviceRunHistoryDTO.setRollupRunAt(LocalDateTime.now());

							rollupDeviceRunHistoryDTOList.add(rollupDeviceRunHistoryDTO);

						}
					}

				}
				startTime = Collections
						.min(rollupDeviceRunHistoryDTOList,
								Comparator.comparing(RollupDeviceRunHistoryDTO::getParameterLastDataAt))
						.getParameterLastDataAt();
				endTime = Collections.max(rollupDeviceRunHistoryDTOList,
						Comparator.comparing(RollupDeviceRunHistoryDTO::getGeneratedUpto)).getGeneratedUpto();

				rollupRunHistoryDTO.setRollupRunAt(LocalDateTime.now());
				rollupRunHistoryDTO.setStartTime(truncateTime(startTime, rollupRunConfig.getIntervalKey()));
				rollupRunHistoryDTO.setEndTime(endTime);
				rollupRunHistoryDTO.setRollupRunConfiguration(rollupRunConfig);
				rollupRunHistoryDTO.setRollupDeviceRunHistory(rollupDeviceRunHistoryDTOList);

				return rollupRunHistoryDTO;

			} else if (!deviceRunHistoryList.isEmpty()) {

				for (RollupDeviceRunHistory deviceRunHistory : deviceRunHistoryList) {
					Set<DeviceParameterInfo> deviceParameterList = deviceRunHistory.getDevice()
							.getDeviceParameterList();
					for (DeviceParameterInfo deviceParameter : deviceParameterList) {
						if (deviceParameter.getParameterStd().getId() == rollupRunConfig.getParameterStd().getId()
								&& !deviceParameter.getIsDeleted()
								&& deviceParameter.getStatus().equalsIgnoreCase(Constants.ACTIVE_STATUS)) {
							if (deviceParameter.getParameterLastArrived().getLastArrivedAt()
									.isAfter(deviceRunHistory.getLastDataAt())) {
								RollupDeviceRunHistoryDTO rollupDeviceRunHistoryDTO = new RollupDeviceRunHistoryDTO();
								rollupDeviceRunHistoryDTO.setRollupDeviceRunHistoryId(deviceRunHistory.getId());
								rollupDeviceRunHistoryDTO.setDevice(deviceRunHistory.getDevice());
								rollupDeviceRunHistoryDTO.setParameterLastDataAt(deviceParameter.getCreationDate());
								rollupDeviceRunHistoryDTO.setGeneratedFrom(truncateTime(
										deviceRunHistory.getLastGeneratedUpto(), rollupRunConfig.getIntervalKey()));
								rollupDeviceRunHistoryDTO
										.setGeneratedUpto(deviceParameter.getParameterLastArrived().getLastArrivedAt());
								rollupDeviceRunHistoryDTO.setRollupRunAt(LocalDateTime.now());

								rollupDeviceRunHistoryDTOList.add(rollupDeviceRunHistoryDTO);

							}

						}
					}
				}
				startTime = Collections
						.min(rollupDeviceRunHistoryDTOList,
								Comparator.comparing(RollupDeviceRunHistoryDTO::getParameterLastDataAt))
						.getParameterLastDataAt();
				endTime = Collections
						.max(rollupDeviceRunHistoryDTOList,
								Comparator.comparing(RollupDeviceRunHistoryDTO::getGeneratedUpto))
						.getParameterLastDataAt();

				rollupRunHistoryDTO.setRollupRunAt(LocalDateTime.now());
				rollupRunHistoryDTO.setStartTime(truncateTime(startTime, rollupRunConfig.getIntervalKey()));
				rollupRunHistoryDTO.setEndTime(endTime);
				rollupRunHistoryDTO.setRollupRunConfiguration(rollupRunConfig);
				rollupRunHistoryDTO.setRollupDeviceRunHistory(rollupDeviceRunHistoryDTOList);

				return rollupRunHistoryDTO;

			}

		} else if (rollupRunConfig.getRollupSrc().equalsIgnoreCase(Constants.ROLLUP_SRC_ROLLUP)) {

			List<RollupRunConfiguration> matchingConfigList = rollupRunConfigList.stream()
					.filter(config -> config.getEntityId() == (rollupRunConfig.getEntityId())
							&& config.getIntervalKey().equalsIgnoreCase(rollupRunConfig.getRollupIntervalKey())
							&& config.getSourceLoad().equals(rollupRunConfig.getSourceLoad())
							&& config.getParameterStd().getId() == (rollupRunConfig.getParameterStd().getId()))
					.collect(Collectors.toList());

			RollupRunHistory rollupRunConfigHistory = rollupRunConfig.getRollupRunHistory().stream()
					.max(Comparator.comparing(RollupRunHistory::getGeneratedUpto)).orElse(null);

			if (rollupRunConfigHistory == null) {
				List<RollupRunHistory> rollupRunHistoryList = new ArrayList<>();

				for (RollupRunConfiguration matchingConfig : matchingConfigList) {
					rollupRunHistoryList.addAll(matchingConfig.getRollupRunHistory());
				}
				startTime = Collections
						.min(rollupRunHistoryList, Comparator.comparing(RollupRunHistory::getGeneratedFrom))
						.getGeneratedFrom();
				endTime = Collections
						.max(rollupRunHistoryList, Comparator.comparing(RollupRunHistory::getGeneratedUpto))
						.getGeneratedUpto();

				rollupRunHistoryDTO.setRollupRunAt(LocalDateTime.now());
				rollupRunHistoryDTO.setStartTime(truncateTime(startTime, rollupRunConfig.getIntervalKey()));
				rollupRunHistoryDTO.setEndTime(endTime);
				rollupRunHistoryDTO.setRollupRunConfiguration(rollupRunConfig);

				return rollupRunHistoryDTO;
			}

			if (rollupRunConfigHistory != null) {
				List<RollupRunHistory> filteredRunHistoryList = matchingConfigList.stream()
						.flatMap(config -> config.getRollupRunHistory().stream())
						.filter(history -> history.getRunAt().isAfter(rollupRunConfigHistory.getRunAt()))
						.collect(Collectors.toList());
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

			List<RollupRunConfiguration> childRollupList = rollupRunConfigRepo
					.findByParentEntityId(rollupRunConfig.getParentEntityId());

			RollupRunHistory runHistory = rollupRunConfig.getRollupRunHistory().stream()
					.max(Comparator.comparing(RollupRunHistory::getGeneratedUpto)).orElse(null);

			if (runHistory == null) {
				List<RollupRunHistory> childRollupRunHistoryList = new ArrayList<>();

				for (RollupRunConfiguration childRollup : childRollupList) {
					childRollupRunHistoryList.addAll(childRollup.getRollupRunHistory());
				}

				startTime = Collections
						.min(childRollupRunHistoryList, Comparator.comparing(RollupRunHistory::getGeneratedFrom))
						.getGeneratedFrom();
				endTime = Collections
						.max(childRollupRunHistoryList, Comparator.comparing(RollupRunHistory::getGeneratedUpto))
						.getGeneratedUpto();

				rollupRunHistoryDTO.setRollupRunAt(LocalDateTime.now());
				rollupRunHistoryDTO.setStartTime(truncateTime(startTime, rollupRunConfig.getIntervalKey()));
				rollupRunHistoryDTO.setEndTime(endTime);
				rollupRunHistoryDTO.setRollupRunConfiguration(rollupRunConfig);

				return rollupRunHistoryDTO;

			}

			if (runHistory != null) {
				List<RollupRunHistory> filteredRunHistoryList = childRollupList.stream()
						.flatMap(config -> config.getRollupRunHistory().stream())
						.filter(history -> history.getRunAt().isAfter(runHistory.getRunAt()))
						.collect(Collectors.toList());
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

		}

		return null;
	}

	private LocalDateTime truncateTime(LocalDateTime time, String rollupInterval) {

		if (rollupInterval.equalsIgnoreCase(Constants.HOUR_INTERVAL)) {
			return time.withMinute(00).withSecond(00);

		} else if (rollupInterval.equalsIgnoreCase(Constants.DAY_INTERVAL)) {
			return time.withHour(00).withMinute(00).withSecond(00);

		} else if (rollupInterval.equalsIgnoreCase(Constants.MONTH_INTERVAL)) {
			return time.withDayOfMonth(1).withHour(00).withMinute(00).withSecond(00);

		} else if (rollupInterval.equalsIgnoreCase(Constants.YEAR_INTERVAL)) {
			return time.withMonth(1).withDayOfMonth(1).withHour(00).withMinute(00).withSecond(00);

		}
		return time;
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
		RequestParameter rollupParamRequest = new RequestParameter();

//		To Handle List of Entities as expected by Data Service
		List<Long> entityIds = new ArrayList<>();
		entityIds.add(rollupRunConfig.getEntityId());

		rollupParamRequest.setAggregateMethod(rollupRunConfig.getRollupConfigStd().getAggr());
		rollupParamRequest.setDsAgg(rollupRunConfig.getRollupConfigStd().getAggr());
		rollupParamRequest.setSourceOrLoad(rollupRunConfig.getSourceLoad());
		rollupParamRequest.setParameterName(rollupRunConfig.getParameterStd().getParamMetric());
		rollupParamRequest.setSourceLoadType(Constants.ENTITY_GROUPING);
		rollupParamRequestList.add(rollupParamRequest);

		rollupEntityRequest.setParams(rollupParamRequestList);
		rollupEntityRequest.setEntityIds(entityIds);
		rollupEntityRequest.setGroupAll(true);
		rollupEntityRequest.setInterval(rollupRunConfig.getRollupIntervalKey());
		rollupEntityRequest.setLayoutId(rollupRunConfig.getLayoutId());
		rollupEntityRequest.setRollUpDataSource(rollupRunConfig.getRollupSrc());
		if (rollupRunConfig.getRollupSrc().equalsIgnoreCase(Constants.ROLLUP_SRC_CHILDROLLUP)) {
			rollupEntityRequest.setShowImmediateChildOnly(true);
		} else {
			rollupEntityRequest.setShowImmediateChildOnly(false);
		}
		rollupEntityRequest.setStartTime(formatDateAndTime(startTime, rollupRunConfig.getTimezone().getRawOffset()));
		rollupEntityRequest.setEndTime(formatDateAndTime(endTime, rollupRunConfig.getTimezone().getRawOffset()));

		return rollupEntityRequest;

	}

	private String formatDateAndTime(LocalDateTime ldt, String offset) {

		IsoDateTimeHandler dateTimeHandler = new IsoDateTimeHandler();

		String ISOFormat = dateTimeHandler.convertToLocalDateTimeWithOffset(ldt, offset);

		return ISOFormat;
	}

	private List<RollupDataResponseDTO> getEntityDataForRollup(EntityParameterDataRequest rollupDatarequestdto) {

		logger.info("Query generated to get value from Data-Service for entity ID : "
				+ rollupDatarequestdto.getEntityIds() + " is : {}", rollupDatarequestdto.toString());

		String response = null;

		try {
			response = webClient.post().uri(dataURI).contentType(MediaType.APPLICATION_JSON)
					.bodyValue(rollupDatarequestdto).retrieve().bodyToMono(String.class).block();

		} catch (Exception e) {
			logger.error("Error in fetching entity values from data service for entity ID : "
					+ rollupDatarequestdto.getEntityIds(), e);
		}

		if (response != null) {
			logger.info("Received response from data service: {}", response);

			try {
				List<RollupDataResponseDTO> dataResponse = convertResponseToDTO(response);
				return dataResponse;

			} catch (JsonProcessingException e) {
				logger.error("Error parsing JSON response", e);
			}

		} else {
			logger.error("Received response from data service : {}", response );
		}
		return null;

	}

	private List<RollupDataResponseDTO> convertResponseToDTO(String response) throws JsonProcessingException {
		ObjectMapper objectMapper = new ObjectMapper();
		return objectMapper.readValue(response, new TypeReference<List<RollupDataResponseDTO>>() {
		});
	}

	private JSONArray prepareDataForPostingToTSDB(List<RollupDataResponseDTO> dataResponse,
			RollupRunConfiguration rollupRunConfig) {
		logger.debug("Preparing Rollup data to post on TSDB : {}", dataResponse);
		JSONArray jsonArray = new JSONArray();

		for (RollupDataResponseDTO response : dataResponse) {
			List<Map<String, String>> dataPoints = response.getData();
			JSONObject tags = new JSONObject();

			for (Map<String, String> dataPoint : dataPoints) {
				JSONObject jsonObject = new JSONObject();

				String timestamp = dataPoint.get("date");
				String value = dataPoint.get("value");

				jsonObject.put("stdParam", response.getParamName());
				jsonObject.put("timestamp", timestamp);
				jsonObject.put("data", value);

				String rollupMetric = generateTSDBMetric(rollupRunConfig);

				tags.put("entityId", response.getEntityID());
				tags.put("loadorsource", response.getSourceOrLoad());
				tags.put("sourceloadtype", response.getSourceLoadType());

				if (rollupRunConfig.getRollupIntervalKey().equalsIgnoreCase(Constants.SHIFT)) {
					rollupMetric = rollupMetric.concat("." + rollupRunConfig.getRollupIntervalKey());
					tags.put("shift", rollupRunConfig.getRollupIntervalKey());
				}

				jsonObject.put("metric", rollupMetric);
				jsonObject.put("tags", tags);
				jsonArray.put(jsonObject);

				logger.info("Prepared Rollup Data to be posted on TSDB: {}", jsonArray);
			}
		}

		return jsonArray;
	}

	private String generateTSDBMetric(RollupRunConfiguration rollupRunConfiguration) {
		String rollupMetric = TSDBFactory.generateTSDBMetric(rollupRunConfiguration.getOrgId(),
				rollupRunConfiguration.getParameterStd().getLabel(), rollupRunConfiguration.getRollupIntervalKey(),
				null);
		return rollupMetric;
	}

}
