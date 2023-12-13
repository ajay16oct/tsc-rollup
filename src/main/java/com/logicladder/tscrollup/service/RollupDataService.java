package com.logicladder.tscrollup.service;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.metrics.StartupStep.Tags;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.json.JSONArray;

import com.logicladder.tscrollup.requestDTO.EntityData;
import com.logicladder.tscrollup.requestDTO.RollupEntityDataRequestDTO;

@Service
public class RollupDataService {

	Logger logger = LoggerFactory.getLogger(RollupService.class);

	private final WebClient webClient;

	@Value("${com.ll.dataServiceURL}")
	private String dataServiceURL;

	public RollupDataService(WebClient webClient) {
		this.webClient = webClient;
	}

	
	
	public void processEntityData() {
		
	}

	private void getEntityDataForRollup(RollupEntityDataRequestDTO rollupDatarequest) {
		
	}
	
	private JSONArray prepareDataForPostingToTSDB(EntityData entityData, Tags tags) {

		logger.debug("Preparing Rollup data to post on TSDB : {}," entityData);
		JSONArray jsonArray = new JSONArray();

		
			net.minidev.json.JSONObject jsonObject = new JSONObject();
			jsonObject.put("appName",value);
			jsonObject.put("orgID",value);
			jsonObject.put("stdParamName",value);
			jsonObject.put("rollupVersion", "v1.rollup");
			jsonObject.put("rollUpInterval",value);
			jsonObject.put("timestamp",value);
			jsonObject.put("data",value);
			if(isShiftData) {
				jsonObject.put("shiftKey", value);
			}
			
			JSONObject tags = new JSONObject();
			tags.put("orgID");
			tags.put("entityID");
			tags.put("loadorsource");
			tags.put("sourceloadtype");
			if(isShiftData) {
				tags.put("Shift");
			}
			jsonObject.put("tags", tags);
			jsonArray.put(jsonObject);
		
		logger.info("Rollup Data to be posted on TSDB {}", jsonArray);
		return jsonArray;
	}

}
