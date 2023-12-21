package com.logicladder.tscrollup.service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.logicladder.tscrollup.DTO.RollupDataResponseDTO;
import com.logicladder.tscrollup.DTO.RollupEntityDataRequestDTO;
import com.logicladder.tscrollup.DTO.RollupEntityParameterDataRequestDTO;
import com.logicladder.tscrollup.model.ParameterLastArrived;
import com.logicladder.tscrollup.model.RollupEntityDeviceMapping;
import com.logicladder.tscrollup.model.RollupRunConfiguration;
import com.logicladder.tscrollup.model.RollupRunHistory;
import com.logicladder.tscrollup.repository.ParameterLastArrivedRepository;
import com.logicladder.tscrollup.repository.RollupEntityDeviceMappingRepository;
import com.logicladder.tscrollup.repository.RollupRunConfigurationRepository;
import com.logicladder.tscrollup.repository.RollupRunHistoryRepository;
import com.logicladder.tscrollup.util.Constants;
import com.logicladder.tscrollup.util.TSDBFactory;

@Service
@Component
public class RollupDataService {

	private static final int MAX_RETRIES = 3;
	private static final int RETRY_DELAY_MS = 1000;

	Logger logger = LoggerFactory.getLogger(RollupDataService.class);

	private final WebClient webClient;

	@Value("${com.ll.dataURI}")
	private String dataURI;

	public RollupDataService(WebClient webClient) {
		this.webClient = webClient;
	}

	@Autowired
	TSDBService tsdbService;

	@Autowired
	RollupRunConfigurationRepository rollupRunConfigRepo;

	@Autowired
	RollupRunHistoryRepository rollupRunHistoryRepo;

	@Autowired
	RollupEntityDeviceMappingRepository rollupEntityDeviceMapRepo;

	@Autowired
	ParameterLastArrivedRepository parameterLastArrivedRepo;

	@Scheduled(cron = "${cron_value_rollup_service}")
	public void processEntityData() {

		List<RollupRunConfiguration> activeRollupConfigurations = rollupRunConfigRepo
				.findByStatusOrderByOrderDesc(Constants.ACTIVE_STATUS);

		if (activeRollupConfigurations.isEmpty()) {
			logger.warn("No active rollup configurations found. Returning from the method.");
			return;
		}

		for (RollupRunConfiguration rollupRunConfig : activeRollupConfigurations) {
			logger.info("Calculating Rollup Data for rollup Config ID : " + rollupRunConfig.getId());

			LocalDateTime startTime = getStartTime(rollupRunConfig);
			LocalDateTime endTime = getEndTime(rollupRunConfig);

			RollupEntityDataRequestDTO rollupEntityRequest = prepareEntityRequestForRollup(rollupRunConfig,
					String.valueOf(startTime.toEpochSecond(ZoneOffset.UTC)),
					String.valueOf(endTime.toEpochSecond(ZoneOffset.UTC)));
			List<RollupDataResponseDTO> dataResponse = getEntityDataForRollup(rollupEntityRequest);

			JSONArray preparedDataForTSDB = prepareDataForPostingToTSDB(dataResponse, rollupRunConfig);
			boolean persistToTSDB = persistDataToTSDB(preparedDataForTSDB);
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

	private LocalDateTime getStartTime(RollupRunConfiguration rollupRunConfig) {
		LocalDateTime startTime = null;
		RollupRunHistory runHistory = rollupRunHistoryRepo
				.findFirstByRollupRunConfigOrderByLastRunAtDesc(rollupRunConfig);

		if (rollupRunConfig.getRollupSrc().equalsIgnoreCase(Constants.ROLLUP_SRC_DEVICE)) {
//			TODO Check If Delayed Device Data has arrived

			if (runHistory == null) {
				List<RollupEntityDeviceMapping> rollupConfigDeviceMap = rollupEntityDeviceMapRepo
						.findByRollupConfigId(rollupRunConfig.getId());

				for (RollupEntityDeviceMapping rollupConfigDevice : rollupConfigDeviceMap) {
					ParameterLastArrived paramLastArrived = parameterLastArrivedRepo.findByDeviceIdAndDeviceParamInfoId(
							rollupConfigDevice.getDeviceId(), rollupRunConfig.getParameterStd().getId());
					LocalDateTime deviceFirstDataAt = paramLastArrived.getCreationDate();

					if (startTime == null || deviceFirstDataAt.isBefore(startTime)) {
						startTime = deviceFirstDataAt;
					}

				}
			}

			if (runHistory != null) {
				startTime = runHistory.getLastGeneratedUpto();
			}

		} else if (rollupRunConfig.getRollupSrc().equalsIgnoreCase(Constants.ROLLUP_SRC_ROLLUP)) {
//			TODO Check If rollup recalculated for Higher Priority

			if (runHistory == null) {
//				check for Higher priority Configstd generated time
				if (rollupRunConfig.getRollupConfigStd().getPriority() != 1) {
					RollupRunConfiguration higherPriorityConfig = rollupRunConfigRepo
							.findByEntityIdAndParameterStd_IdAndSourceLoadAndRollupConfigStd_Priority(
									rollupRunConfig.getEntityId(), rollupRunConfig.getParameterStd(),
									rollupRunConfig.getSourceLoad(),
									rollupRunConfig.getRollupConfigStd().getPriority() - 1);

					RollupRunHistory higherPriorityRH = rollupRunHistoryRepo
							.findFirstByRollupRunConfigOrderByLastRunAtDesc(higherPriorityConfig);

					startTime = higherPriorityRH.getLastGeneratedFrom();
				}

			}
			if (runHistory != null) {
				startTime = runHistory.getLastGeneratedUpto();
			}

		} else if (rollupRunConfig.getRollupSrc().equalsIgnoreCase(Constants.ROLLUP_SRC_CHILDROLLUP)) {
//			TODO Check if Child rollup recalculated
			if (runHistory == null) {
				List<RollupRunConfiguration> ChildEntityConfigs = rollupRunConfigRepo
						.findByLayoutIdAndParameterStd_IdAndAndSourceLoadAndOrder(rollupRunConfig.getLayoutId(),
								rollupRunConfig.getParameterStd().getId(), rollupRunConfig.getSourceLoad(),
								rollupRunConfig.getOrder() + 1);
				for (RollupRunConfiguration ChildEntityConfig : ChildEntityConfigs) {
					RollupRunHistory childRH = rollupRunHistoryRepo
							.findFirstByRollupRunConfigOrderByLastRunAtDesc(ChildEntityConfig);
					LocalDateTime childRollupStartFrom = childRH.getLastGeneratedFrom();
					if (startTime == null || childRollupStartFrom.isBefore(startTime)) {
						startTime = childRollupStartFrom;
					}
				}
			}
		}

		return startTime;

	}

	private LocalDateTime getEndTime(RollupRunConfiguration rollupRunConfig) {
		LocalDateTime endTime = null;

		if (rollupRunConfig.getRollupSrc().equalsIgnoreCase(Constants.ROLLUP_SRC_DEVICE)) {

			List<RollupEntityDeviceMapping> rollupConfigDeviceMap = rollupEntityDeviceMapRepo
					.findByRollupConfigId(rollupRunConfig.getId());

			for (RollupEntityDeviceMapping rollupConfigDevice : rollupConfigDeviceMap) {
				ParameterLastArrived paramLastArrived = parameterLastArrivedRepo.findByDeviceIdAndDeviceParamInfoId(
						rollupConfigDevice.getDeviceId(), rollupRunConfig.getParameterStd().getId());
				LocalDateTime deviceLastDataAt = paramLastArrived.getLastArrivedAt();

				RollupRunHistory runHistory = rollupRunHistoryRepo
						.findFirstByRollupRunConfig_IdOrderByLastRunAtDesc(rollupRunConfig.getId());

				if (endTime == null) {
					endTime = deviceLastDataAt;
				}

				if (endTime != null) {
					if (runHistory.getLastGeneratedUpto().isAfter(endTime))
						continue;
				}

				if (endTime != null && deviceLastDataAt.isAfter(endTime)) {
					endTime = deviceLastDataAt;
				}
				RollupEntityDeviceMapping rollupDeviceMap = new RollupEntityDeviceMapping();
				rollupDeviceMap.setDeviceParamLastDataAt(deviceLastDataAt);

			}

		} else if (rollupRunConfig.getRollupSrc().equalsIgnoreCase(Constants.ROLLUP_SRC_ROLLUP)) {

//				checking for Higher priority Configstd generated time
			if (rollupRunConfig.getRollupConfigStd().getPriority() != 1) {
				RollupRunConfiguration higherPriorityConfig = rollupRunConfigRepo
						.findByEntityIdAndParameterStd_IdAndSourceLoadAndRollupConfigStd_Priority(
								rollupRunConfig.getEntityId(), rollupRunConfig.getParameterStd(),
								rollupRunConfig.getSourceLoad(),
								rollupRunConfig.getRollupConfigStd().getPriority() - 1);

				RollupRunHistory higherPriorityRH = rollupRunHistoryRepo
						.findFirstByRollupRunConfigOrderByLastRunAtDesc(higherPriorityConfig);

				endTime = higherPriorityRH.getLastGeneratedUpto();
			}

		} else if (rollupRunConfig.getRollupSrc().equalsIgnoreCase(Constants.ROLLUP_SRC_CHILDROLLUP)) {
			List<RollupRunConfiguration> ChildEntityConfigs = rollupRunConfigRepo
					.findByLayoutIdAndParameterStd_IdAndAndSourceLoadAndOrder(rollupRunConfig.getLayoutId(),
							rollupRunConfig.getParameterStd().getId(), rollupRunConfig.getSourceLoad(),
							rollupRunConfig.getOrder() + 1);
			for (RollupRunConfiguration ChildEntityConfig : ChildEntityConfigs) {
				RollupRunHistory childRH = rollupRunHistoryRepo
						.findFirstByRollupRunConfigOrderByLastRunAtDesc(ChildEntityConfig);
				LocalDateTime childRollupEndTime = childRH.getLastGeneratedUpto();
				if (endTime == null || childRollupEndTime.isAfter(endTime)) {
					endTime = childRollupEndTime;
				}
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

				jsonObject.put("stdParamName", response.getParamLabel());
				jsonObject.put("timestamp", timestamp);
				jsonObject.put("data", value);

				String rollupMetric = generateTSDBMetric(rollupRunConfig);

				tags.put("orgID", response.getOrgID());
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

	public boolean persistDataToTSDB(JSONArray preparedDataForTSDB) {
		ObjectMapper mapper = new ObjectMapper();
		String data;
		try {
			data = mapper.writeValueAsString(preparedDataForTSDB);
		} catch (JsonProcessingException e) {
			throw new RuntimeException(e);
		}
		logger.debug("Persisting data: {}", data);

		for (int retryCount = 0; retryCount < MAX_RETRIES; retryCount++) {
			try {
				long time1 = System.currentTimeMillis();
				ResponseEntity<String> response = tsdbService.postData(data);
				long time2 = System.currentTimeMillis();
				logger.info("Time(ms) taken by tsdb to persist: {}", time2 - time1);

				if (response != null && response.getStatusCode().is2xxSuccessful()) {
					logger.debug("Response code from db: {}", response.getStatusCodeValue());
					return true;
				} else {
					logger.error("Failed to persist data to tsdb. Response: {}", response);
				}
			} catch (Exception e) {
				logger.error("Error persisting data (Retrying).", e);
				logger.info("Retrying after 1000 ms");
				try {
					Thread.sleep(RETRY_DELAY_MS);
				} catch (InterruptedException e1) {
					logger.error("Error in Thread Sleep: ", e);
				}
			}
		}

		return false;
	}

}
