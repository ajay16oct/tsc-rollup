package com.logicladder.tscrollup.service;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.metrics.StartupStep.Tags;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.json.JSONArray;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.logicladder.tscrollup.model.RollupRunConfiguration;
import com.logicladder.tscrollup.repository.RollupRunConfigurationRepository;
import com.logicladder.tscrollup.requestDTO.RollupEntityDataRequestDTO;
import com.logicladder.tscrollup.requestDTO.RollupEntityParameterDataRequestDTO;
import com.logicladder.tscrollup.responseDTO.RollupEntityDataResponseDTO;
import com.logicladder.tscrollup.util.Constants;

import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

@Service
public class RollupDataService {

	Logger logger = LoggerFactory.getLogger(RollupService.class);

	private final WebClient webClient;

	@Value("${com.ll.dataServiceURL}")
	private String dataServiceURL;

	public RollupDataService(WebClient webClient) {
		this.webClient = webClient;
	}

	@Autowired
	TSDBService tsdbService;

	@Autowired
	RollupRunConfigurationRepository rollupRunConfigRepo;

	public void processEntityData() {

		List<RollupRunConfiguration> activeRollupConfigurations = rollupRunConfigRepo
				.findAllByStatus(Constants.ACTIVE_STATUS);
		for (RollupRunConfiguration rollupRunConfig : activeRollupConfigurations) {

			RollupEntityDataRequestDTO rollupEntityRequest = prepareEntityDataForRollup(rollupRunConfig);
			RollupEntityDataResponseDTO rolledupDataResponse = getEntityDataForRollup(rollupEntityRequest);
//			TODO Add tags
			List<JSONArray> preparedDataForTSDB = prepareDataForPostingToTSDB(rolledupDataResponse, tags);
			boolean persistToTSDB = persistDataToTSDB(preparedDataForTSDB);
			if (persistToTSDB) {
				logger.info("Rollup Data persited on TSDB for entityId" + rollupRunConfig.getEntityId());
			} else {
				logger.error("Error persisting Data on TSDB for entityId" + rollupRunConfig.getEntityId());
			}

		}

	}

	private RollupEntityDataRequestDTO prepareEntityDataForRollup(RollupRunConfiguration rollupRunConfig) {

		RollupEntityDataRequestDTO rollupEntityRequest = new RollupEntityDataRequestDTO();
		RollupEntityParameterDataRequestDTO rollupParamRequest = new RollupEntityParameterDataRequestDTO();

		rollupParamRequest.setAggregateMethod(rollupRunConfig.getRollupConfigStd().getAggr());
		rollupParamRequest.setDsAgg(rollupRunConfig.getRollupConfigStd().getAggr());
		rollupParamRequest.setSourceOrLoad(rollupRunConfig.getSourceOrLoad());
		rollupParamRequest.setParameterName(rollupRunConfig.getParameterStd().getParamKey());

		rollupEntityRequest.setParams(rollupParamRequest);
		rollupEntityRequest.setEntityId(rollupRunConfig.getEntityId());
		rollupEntityRequest.setGroupAll(true);
		rollupEntityRequest.setInterval(rollupRunConfig.getRollupIntervalKey());
		rollupEntityRequest.setLayoutId(rollupRunConfig.getLayoutId());
		rollupEntityRequest.setRollUpDataSource(rollupRunConfig.getRollupSrc());
		rollupEntityRequest.setShowImmediateChildOnly(true);
		rollupEntityRequest.setStartTime(null);
		rollupEntityRequest.setEndTime(null);

		return rollupEntityRequest;

	}

	private RollupEntityDataResponseDTO getEntityDataForRollup(RollupEntityDataRequestDTO rollupDatarequestdto) {

		String response = webClient.post().uri(dataServiceURL).contentType(MediaType.APPLICATION_JSON)
				.bodyValue(rollupDatarequestdto).retrieve().bodyToMono(String.class).block();

		if (response != null) {
			logger.info("Received response from data service: {}", response);

			try {
				ObjectMapper objectMapper = new ObjectMapper();
				JsonNode jsonNode = objectMapper.readTree(response);

			} catch (JsonProcessingException e) {
				logger.error("Error parsing JSON response", e);
			}

		} else {
			logger.error("Received null response from data service");
		}
		return null;

	}

	private JSONArray prepareDataForPostingToTSDB(RollupEntityDataResponseDTO entityDataResponse, Tags tags) {

		logger.debug("Preparing Rollup data to post on TSDB : {}", entityDataResponse);
		JSONArray jsonArray = new JSONArray();

		net.minidev.json.JSONObject jsonObject = new JSONObject();
		jsonObject.put("appName", value);
		jsonObject.put("orgID", value);
		jsonObject.put("stdParamName", value);
		jsonObject.put("rollupVersion", "v1.rollup");
		jsonObject.put("rollUpInterval", value);
		jsonObject.put("timestamp", value);
		jsonObject.put("data", value);
		if (isShiftData) {
			jsonObject.put("shiftKey", value);
		}

		JSONObject tags = new JSONObject();
		tags.put("orgID");
		tags.put("entityId");
		tags.put("loadorsource");
		tags.put("sourceloadtype");
		if (isShiftData) {
			tags.put("Shift");
		}
		jsonObject.put("tags", tags);
		jsonArray.put(jsonObject);

		logger.info("Rollup Data to be posted on TSDB {}", jsonArray);
		return jsonArray;
	}

	public boolean persistDataToTSDB(List<JSONArray> dps) {
		ObjectMapper mapper = new ObjectMapper();
		String data;
		try {
			data = mapper.writeValueAsString(dps);
		} catch (JsonProcessingException e) {
			throw new RuntimeException(e);
		}
		logger.debug("Persisting data - {}", data);

		int maxRetries = 5;
		for (int retryCount = 0; retryCount < maxRetries; retryCount++) {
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
					Thread.sleep(1000);
				} catch (InterruptedException e1) {
					logger.error("Error in Thread Sleep: ", e);
				}
			}
		}

		return false;
	}

}
