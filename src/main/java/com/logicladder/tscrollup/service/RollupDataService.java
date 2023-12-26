package com.logicladder.tscrollup.service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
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
import com.logicladder.tscrollup.DTO.RollupDataResponseDTO;
import com.logicladder.tscrollup.DTO.RollupEntityDataRequestDTO;
import com.logicladder.tscrollup.DTO.RollupEntityParameterDataRequestDTO;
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

@Service
@Component
public class RollupDataService {

	Logger logger = LoggerFactory.getLogger(RollupDataService.class);

	private final WebClient webClient;

	@Value("${com.ll.dataURI}")
	private String dataURI;

	@Value("${com.ll.dataServiceURL}")
	private String dataServiceURL;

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
			logger.debug("Toatl active rollup Configurations found : " + activeRollupConfigurationList.size());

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

	private void processrollupRunConfig(List<RollupRunConfiguration> rollupRunConfigList) {

		logger.info("Calculating rollup for Layout ID : " + rollupRunConfigList.get(0).getLayoutId());
		for (RollupRunConfiguration rollupRunConfig : rollupRunConfigList) {
			logger.info("Calculating rollup for entity ID : " + rollupRunConfig.getEntityId());

			LocalDateTime startTime = getStartTime(rollupRunConfig, rollupRunConfigList);
			LocalDateTime endTime = getEndTime(rollupRunConfig, rollupRunConfigList);
			logger.info("For rollup run Config ID : " + rollupRunConfig.getId() + " Start Time is : " + startTime
					+ " and End Time is : " + endTime);

			RollupEntityDataRequestDTO rollupEntityRequest = prepareEntityRequestForRollup(rollupRunConfig,
					String.valueOf(startTime.toEpochSecond(ZoneOffset.UTC)),
					String.valueOf(endTime.toEpochSecond(ZoneOffset.UTC)));
			List<RollupDataResponseDTO> dataResponse = getEntityDataForRollup(rollupEntityRequest);

			JSONArray preparedDataForTSDB = prepareDataForPostingToTSDB(dataResponse, rollupRunConfig);
			boolean persistToTSDB = tsdbFactory.persistDataToTSDB(preparedDataForTSDB);
			if (persistToTSDB) {
				logger.info("Rollup Data persited on TSDB for entityId" + rollupRunConfig.getEntityId());
				saveRollupRunHistory(rollupRunConfig, startTime, endTime);

			} else {
				logger.error("Error persisting Data on TSDB for entityId" + rollupRunConfig.getEntityId());
			}
		}
	}

	private void saveRollupRunHistory(RollupRunConfiguration rollupRunConfig, LocalDateTime startTime,
			LocalDateTime endTime) {
		RollupRunHistory rollupRunHistory = new RollupRunHistory();

		rollupRunHistory.setRollupRunConfig(rollupRunConfig);
		rollupRunHistory.setLastGeneratedFrom(startTime);
		rollupRunHistory.setLastGeneratedUpto(endTime);
		rollupRunHistory.setLastRunAt(LocalDateTime.now());

		rollupRunHistoryRepo.save(rollupRunHistory);
		logger.info("Rollup Data persisted on TSDB for entityId {}", rollupRunConfig.getEntityId());
	}

	private LocalDateTime getStartTime(RollupRunConfiguration rollupRunConfig,
			List<RollupRunConfiguration> rollupRunConfigList) {

		LocalDateTime startTime = null;

		if (rollupRunConfig.getRollupSrc().equalsIgnoreCase(Constants.ROLLUP_SRC_DEVICE)) {

			List<RollupDeviceRunHistory> deviceRunHistoryList = rollupRunConfig.getRollupDeviceRunHistory();

			if (deviceRunHistoryList.isEmpty()) {
				logger.info("Generating device rollup for entity ID : " + rollupRunConfig.getEntityId()
						+ " for first time.");
				List<RollupDeviceRunHistory> deviceList = new ArrayList<>();

				List<EntityDeviceMapping> entityDeviceMappingList = entityDeviceMapRepo
						.findByEntities_IdAndPropertiesIsNotEmpty(rollupRunConfig.getEntityId());

				for (EntityDeviceMapping entityDeviceMapping : entityDeviceMappingList) {
					Set<DeviceParameterInfo> deviceParameterList = entityDeviceMapping.getDevice()
							.getDeviceParameterList();
					for (DeviceParameterInfo deviceParameter : deviceParameterList) {
						if (deviceParameter.getParameterStd().getId() == rollupRunConfig.getParameterStd().getId()
								&& !deviceParameter.getIsDeleted()
								&& deviceParameter.getStatus().equalsIgnoreCase(Constants.ACTIVE_STATUS)) {
							RollupDeviceRunHistory device = new RollupDeviceRunHistory();

							device.setDevice(entityDeviceMapping.getDevice());
							device.setLastDataAt(deviceParameter.getCreationDate());
							device.setRollupRunConfiguration(rollupRunConfig);
							deviceList.add(device);
							break;
						}
					}

				}

				rollupDeviceRunHistoryRepo.saveAllAndFlush(deviceList);

				return deviceList.stream().min(Comparator.comparing(RollupDeviceRunHistory::getLastDataAt))
						.map(RollupDeviceRunHistory::getLastDataAt).orElse(null);

			} else if (!deviceRunHistoryList.isEmpty()) {

				List<RollupDeviceRunHistory> rollupDeviceRunHistoryList = new ArrayList<>();

				for (RollupDeviceRunHistory deviceRunHistory : deviceRunHistoryList) {
					Set<DeviceParameterInfo> deviceParameterList = deviceRunHistory.getDevice()
							.getDeviceParameterList();
					for (DeviceParameterInfo deviceParameter : deviceParameterList) {
						if (deviceParameter.getParameterStd().getId() == rollupRunConfig.getParameterStd().getId()
								&& !deviceParameter.getIsDeleted()
								&& deviceParameter.getStatus().equalsIgnoreCase(Constants.ACTIVE_STATUS)) {
							if (deviceParameter.getParameterLastArrived().getLastArrivedAt()
									.isAfter(deviceRunHistory.getLastDataAt())) {
								RollupDeviceRunHistory rollupDeviceRunHistory = new RollupDeviceRunHistory();
								rollupDeviceRunHistory.setId(deviceRunHistory.getId());
								rollupDeviceRunHistory.setDevice(deviceRunHistory.getDevice());
								rollupDeviceRunHistory
										.setLastDataAt(deviceParameter.getParameterLastArrived().getLastArrivedAt());

								rollupDeviceRunHistoryList.add(deviceRunHistory);
							}

						}
					}
				}
				rollupDeviceRunHistoryRepo.saveAllAndFlush(rollupDeviceRunHistoryList);

				return rollupDeviceRunHistoryList.stream()
						.min(Comparator.comparing(RollupDeviceRunHistory::getLastDataAt))
						.map(RollupDeviceRunHistory::getLastDataAt).orElse(null);

			}

		} else if (rollupRunConfig.getRollupSrc().equalsIgnoreCase(Constants.ROLLUP_SRC_ROLLUP)) {

			List<RollupRunConfiguration> matchingConfigList = rollupRunConfigList.stream()
					.filter(config -> config.getEntityId().equals(rollupRunConfig.getEntityId())
							&& config.getIntervalKey().equals(rollupRunConfig.getRollupIntervalKey())
							&& config.getSourceLoad().equals(rollupRunConfig.getSourceLoad())
							&& config.getParameterStd().getId().equals(rollupRunConfig.getParameterStd().getId()))
					.collect(Collectors.toList());

			RollupRunHistory runHistory = rollupRunConfig.getRollupRunHistory().stream()
					.max(Comparator.comparing(RollupRunHistory::getLastGeneratedUpto)).orElse(null);
			List<RollupRunHistory> rollupRunHistoryList = new ArrayList<>();

			if (runHistory == null) {

				for (RollupRunConfiguration matchingConfig : matchingConfigList) {
					rollupRunHistoryList.addAll(matchingConfig.getRollupRunHistory());
				}

				return rollupRunHistoryList.stream().min(Comparator.comparing(RollupRunHistory::getLastGeneratedFrom))
						.map(RollupRunHistory::getLastGeneratedFrom).orElse(null);

			}

			if (runHistory != null) {
				List<RollupRunHistory> filteredRunHistoryList = matchingConfigList.stream()
						.flatMap(config -> config.getRollupRunHistory().stream())
						.filter(history -> history.getLastRunAt().isAfter(runHistory.getLastRunAt()))
						.collect(Collectors.toList());

				return filteredRunHistoryList.stream().min(Comparator.comparing(RollupRunHistory::getLastGeneratedFrom))
						.map(RollupRunHistory::getLastGeneratedFrom).orElse(null);

			}

		} else if (rollupRunConfig.getRollupSrc().equalsIgnoreCase(Constants.ROLLUP_SRC_CHILDROLLUP)) {

			List<RollupRunHistory> childRollupRunHistoryList = new ArrayList<>();

			List<RollupRunConfiguration> childRollupList = rollupRunConfigRepo
					.findByParentEntityId(rollupRunConfig.getParentEntityId());

			RollupRunHistory runHistory = rollupRunConfig.getRollupRunHistory().stream()
					.max(Comparator.comparing(RollupRunHistory::getLastGeneratedUpto)).orElse(null);

			if (runHistory == null) {

				for (RollupRunConfiguration childRollup : childRollupList) {
					childRollupRunHistoryList.addAll(childRollup.getRollupRunHistory());
				}

				return childRollupRunHistoryList.stream()
						.min(Comparator.comparing(RollupRunHistory::getLastGeneratedFrom))
						.map(RollupRunHistory::getLastGeneratedFrom).orElse(null);

			}

			if (runHistory != null) {
				List<RollupRunHistory> filteredRunHistoryList = childRollupList.stream()
						.flatMap(config -> config.getRollupRunHistory().stream())
						.filter(history -> history.getLastRunAt().isAfter(runHistory.getLastRunAt()))
						.collect(Collectors.toList());

				return filteredRunHistoryList.stream().min(Comparator.comparing(RollupRunHistory::getLastGeneratedFrom))
						.map(RollupRunHistory::getLastGeneratedFrom).orElse(null);
			}

		}

		return startTime;
	}

	private LocalDateTime getEndTime(RollupRunConfiguration rollupRunConfig,
			List<RollupRunConfiguration> rollupRunConfigList) {
		LocalDateTime endTime = null;

		if (rollupRunConfig.getRollupSrc().equalsIgnoreCase(Constants.ROLLUP_SRC_DEVICE)) {

			List<RollupDeviceRunHistory> rollupDeviceRunHistoryList = rollupRunConfig.getRollupDeviceRunHistory();

			if (!rollupDeviceRunHistoryList.isEmpty()) {

				for (RollupDeviceRunHistory rollupDeviceRunHistory : rollupDeviceRunHistoryList) {
					Set<DeviceParameterInfo> deviceParameterList = rollupDeviceRunHistory.getDevice()
							.getDeviceParameterList();

					for (DeviceParameterInfo deviceParameter : deviceParameterList) {
						if (deviceParameter.getParameterStd().getId() == rollupRunConfig.getParameterStd().getId()
								&& !deviceParameter.getIsDeleted()
								&& deviceParameter.getStatus().equalsIgnoreCase(Constants.ACTIVE_STATUS)) {
							if (deviceParameter.getParameterLastArrived().getLastArrivedAt()
									.isAfter(rollupDeviceRunHistory.getLastDataAt())) {
								RollupDeviceRunHistory rdrh = new RollupDeviceRunHistory();
								rdrh.setDevice(rollupDeviceRunHistory.getDevice());
								rdrh.setId(rollupDeviceRunHistory.getId());
								rdrh.setLastDataAt(deviceParameter.getParameterLastArrived().getLastArrivedAt());

								rollupDeviceRunHistoryList.add(rollupDeviceRunHistory);
							}

						}
					}

					endTime = rollupDeviceRunHistoryList.stream()
							.max(Comparator.comparing(RollupDeviceRunHistory::getLastDataAt))
							.map(RollupDeviceRunHistory::getLastDataAt).orElse(null);

				}

			} else if (rollupDeviceRunHistoryList.isEmpty()) {

				logger.info("Fetching device lastData at for entity ID : " + rollupRunConfig.getEntityId()
						+ " for first time.");
				List<RollupDeviceRunHistory> deviceList = new ArrayList<>();

				List<EntityDeviceMapping> entityDeviceMappingList = entityDeviceMapRepo
						.findByEntities_IdAndPropertiesIsNotEmpty(rollupRunConfig.getEntityId());

				for (EntityDeviceMapping entityDeviceMapping : entityDeviceMappingList) {
					Set<DeviceParameterInfo> deviceParameterList = entityDeviceMapping.getDevice()
							.getDeviceParameterList();
					for (DeviceParameterInfo deviceParameter : deviceParameterList) {
						if (deviceParameter.getParameterStd().getId() == rollupRunConfig.getParameterStd().getId()
								&& !deviceParameter.getIsDeleted()
								&& deviceParameter.getStatus().equalsIgnoreCase(Constants.ACTIVE_STATUS)) {
							RollupDeviceRunHistory device = new RollupDeviceRunHistory();

							device.setLastDataAt(deviceParameter.getParameterLastArrived().getLastArrivedAt());
							device.setRollupRunConfiguration(rollupRunConfig);
							deviceList.add(device);
							break;
						}
					}

				}

				return deviceList.stream().min(Comparator.comparing(RollupDeviceRunHistory::getLastDataAt))
						.map(RollupDeviceRunHistory::getLastDataAt).orElse(null);

			}

		} else if (rollupRunConfig.getRollupSrc().equalsIgnoreCase(Constants.ROLLUP_SRC_ROLLUP)) {

			List<RollupRunConfiguration> matchingConfigList = rollupRunConfigList.stream()
					.filter(config -> config.getEntityId().equals(rollupRunConfig.getEntityId())
							&& config.getIntervalKey().equals(rollupRunConfig.getRollupIntervalKey())
							&& config.getSourceLoad().equals(rollupRunConfig.getSourceLoad())
							&& config.getParameterStd().getId().equals(rollupRunConfig.getParameterStd().getId()))
					.collect(Collectors.toList());

			RollupRunHistory runHistory = rollupRunConfig.getRollupRunHistory().stream()
					.max(Comparator.comparing(RollupRunHistory::getLastGeneratedUpto)).orElse(null);
			List<RollupRunHistory> rollupRunHistoryList = new ArrayList<>();

			if (runHistory == null) {

				for (RollupRunConfiguration matchingConfig : matchingConfigList) {
					rollupRunHistoryList.addAll(matchingConfig.getRollupRunHistory());
				}

				return rollupRunHistoryList.stream().max(Comparator.comparing(RollupRunHistory::getLastGeneratedUpto))
						.map(RollupRunHistory::getLastGeneratedFrom).orElse(null);

			}

			if (runHistory != null) {
				List<RollupRunHistory> filteredRunHistoryList = matchingConfigList.stream()
						.flatMap(config -> config.getRollupRunHistory().stream())
						.filter(history -> history.getLastRunAt().isAfter(runHistory.getLastRunAt()))
						.collect(Collectors.toList());

				return filteredRunHistoryList.stream().max(Comparator.comparing(RollupRunHistory::getLastGeneratedUpto))
						.map(RollupRunHistory::getLastGeneratedFrom).orElse(null);

			}

		} else if (rollupRunConfig.getRollupSrc().equalsIgnoreCase(Constants.ROLLUP_SRC_CHILDROLLUP)) {

			List<RollupRunHistory> childRollupRunHistoryList = new ArrayList<>();

			List<RollupRunConfiguration> childRollupList = rollupRunConfigRepo
					.findByParentEntityId(rollupRunConfig.getParentEntityId());

			RollupRunHistory runHistory = rollupRunConfig.getRollupRunHistory().stream()
					.max(Comparator.comparing(RollupRunHistory::getLastGeneratedUpto)).orElse(null);

			if (runHistory == null) {

				for (RollupRunConfiguration childRollup : childRollupList) {
					childRollupRunHistoryList.addAll(childRollup.getRollupRunHistory());
				}

				return childRollupRunHistoryList.stream()
						.max(Comparator.comparing(RollupRunHistory::getLastGeneratedUpto))
						.map(RollupRunHistory::getLastGeneratedFrom).orElse(null);

			}

			if (runHistory != null) {
				List<RollupRunHistory> filteredRunHistoryList = childRollupList.stream()
						.flatMap(config -> config.getRollupRunHistory().stream())
						.filter(history -> history.getLastRunAt().isAfter(runHistory.getLastRunAt()))
						.collect(Collectors.toList());

				return filteredRunHistoryList.stream().max(Comparator.comparing(RollupRunHistory::getLastGeneratedUpto))
						.map(RollupRunHistory::getLastGeneratedFrom).orElse(null);
			}

		}

		return endTime;
	}

	private RollupEntityDataRequestDTO prepareEntityRequestForRollup(RollupRunConfiguration rollupRunConfig,
			String startTime, String endTime) {

		RollupEntityDataRequestDTO rollupEntityRequest = new RollupEntityDataRequestDTO();
		RollupEntityParameterDataRequestDTO rollupParamRequest = new RollupEntityParameterDataRequestDTO();

		rollupParamRequest.setAggregateMethod(rollupRunConfig.getRollupConfigStd().getAggr());
		rollupParamRequest.setDsAgg(rollupRunConfig.getRollupConfigStd().getAggr());
		rollupParamRequest.setSourceOrLoad(rollupRunConfig.getSourceLoad());
		rollupParamRequest.setParameterName(rollupRunConfig.getParameterStd().getParamKey());
		rollupParamRequest.setSourceLoadType(Constants.ENTITY_GROUPING);

		rollupEntityRequest.setParams(rollupParamRequest);
		rollupEntityRequest.setEntityId(rollupRunConfig.getEntityId());
		rollupEntityRequest.setGroupAll(true);
		rollupEntityRequest.setInterval(rollupRunConfig.getRollupIntervalKey());
		rollupEntityRequest.setLayoutId(rollupRunConfig.getLayoutId());
		rollupEntityRequest.setRollUpDataSource(rollupRunConfig.getRollupSrc());
		if (rollupRunConfig.getRollupSrc().equalsIgnoreCase(Constants.ROLLUP_SRC_CHILDROLLUP)) {
			rollupEntityRequest.setShowImmediateChildOnly(true);
		} else {
			rollupEntityRequest.setShowImmediateChildOnly(false);
		}
		rollupEntityRequest.setStartTime(startTime);
		rollupEntityRequest.setEndTime(endTime);

		return rollupEntityRequest;

	}

	private List<RollupDataResponseDTO> getEntityDataForRollup(RollupEntityDataRequestDTO rollupDatarequestdto) {

		String response = webClient.post().uri(dataURI).contentType(MediaType.APPLICATION_JSON)
				.bodyValue(rollupDatarequestdto).retrieve().bodyToMono(String.class).block();

		if (response != null) {
			logger.info("Received response from data service: {}", response);

			try {
				List<RollupDataResponseDTO> dataResponse = convertResponseToDTO(response);
				return dataResponse;

			} catch (JsonProcessingException e) {
				logger.error("Error parsing JSON response", e);
			}

		} else {
			logger.error("Received null response from data service");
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
