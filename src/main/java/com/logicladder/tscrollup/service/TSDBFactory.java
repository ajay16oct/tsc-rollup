package com.logicladder.tscrollup.service;

import java.time.LocalDateTime;
import java.time.ZoneId;

import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import com.logicladder.tscrollup.util.Constants;

@Service
public class TSDBFactory {

	@Autowired
	TSDBService tsdbService;

	private static final int MAX_RETRIES = 3;
	private static final int RETRY_DELAY_MS = 1000;

	Logger logger = LoggerFactory.getLogger(TSDBFactory.class);

	public static String generateTSDBMetric(Long orgId, String paramKey, String intervalKey) {
		String rollupMetric = Constants.ROLLUP_HEADER + orgId + "." + paramKey + ".rollup.v1." + intervalKey;

		return rollupMetric;
	}

	public boolean persistDataToTSDB(JSONArray preparedDataForTSDB) {

		for (int retryCount = 0; retryCount < MAX_RETRIES; retryCount++) {
			try {
				long time1 = System.currentTimeMillis();
				ResponseEntity<String> response = tsdbService.postData(preparedDataForTSDB);
				long time2 = System.currentTimeMillis();
				logger.info("Time(ms) taken by tsdb to persist: {}", time2 - time1);

				if (response != null && response.getStatusCode().is2xxSuccessful()) {
					logger.debug("Response code from db: {}", response.getStatusCodeValue());
					return true;
				} else {
					logger.error("Failed to persist data to tsdb response received: {}", response);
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

	public void createAndPostTSDBMetric(Long orgId, String paramMetric, String intervalKey) {
		String rollupMetric = generateTSDBMetric(orgId, paramMetric, intervalKey);
		JSONArray jsonArray = new JSONArray();

		JSONObject jsonObject = new JSONObject();
		JSONObject tags = new JSONObject();

		jsonObject.put("stdParam", paramMetric);
		jsonObject.put("timestamp", LocalDateTime.now().atZone(ZoneId.of("UTC")).toInstant().toEpochMilli());
		jsonObject.put("value", 0L);
		jsonObject.put("metric", rollupMetric);

		tags.put("entityId", String.valueOf(-1));
		jsonObject.put("tags", tags);

		jsonArray.put(jsonObject);

		boolean persistToTSDB = persistDataToTSDB(jsonArray);

		if (persistToTSDB) {
			logger.info("Metric Created on TSDB");
		} else {
			logger.error("Error Creating metric on TSDB: " + jsonArray);
		}
	}

}
