package com.logicladder.tscrollup.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.logicladder.tscrollup.DTO.GenerateRollupRequestDTO;
import com.logicladder.tscrollup.service.EntitySyncService;
import com.logicladder.tscrollup.service.RollupDataService;

@RestController
@CrossOrigin
// Only Added to test the Rollup Application
public class RollupController {

	@Autowired
	EntitySyncService entitySyncService;

	@Autowired
	RollupDataService rollupDataService;

	Logger logger = LoggerFactory.getLogger(RollupController.class);

	@PostMapping("/rollup/entity/sync")
	public ResponseEntity<?> syncEntitiesRollupRunConfiguration() {
		logger.info("entity sync request recived from api");
		entitySyncService.syncLayoutRollupRunConfiguration();
		return ResponseEntity.ok(true);
	}

	@PostMapping("/layout/{layoutID}/rollup")
	public ResponseEntity<?> processRollupConfigData(@PathVariable("layoutID") Long layoutID,
			@RequestBody GenerateRollupRequestDTO requestDTO) {
		logger.info("Generate rollup for layoutID:{}, startTime:{}, endTime:{}", layoutID, requestDTO.getStartTime(),
				requestDTO.getEndTime());
		rollupDataService.generateRollup(layoutID, requestDTO.getStartTime(), requestDTO.getEndTime());
		return ResponseEntity.ok(true);
	}

	@PostMapping("/rollup/process/data")
	public ResponseEntity<?> startRollupDataService(@RequestBody GenerateRollupRequestDTO requestDTO) {
		logger.info("Generate rollup for startTime:{}, endTime:{}", requestDTO.getStartTime(), requestDTO.getEndTime());
		rollupDataService.generateRollup(null, requestDTO.getStartTime(), requestDTO.getEndTime());
		return ResponseEntity.ok(true);

	}

}
