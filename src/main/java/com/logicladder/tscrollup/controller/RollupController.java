package com.logicladder.tscrollup.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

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
		entitySyncService.syncEntitiesRollupRunConfiguration();
		return ResponseEntity.ok(true);
	}

	@PostMapping("/rollup/{layoutID}/data")
	public ResponseEntity<?> processRollupConfigData(@PathVariable("layoutID") Long layoutID) {
		logger.info("API request received to process rollup for config ID : " + layoutID);
		rollupDataService.processEntityData(layoutID);
		return ResponseEntity.ok(true);
	}

	@PostMapping("/rollup/process/data")
	public ResponseEntity<?> startRollupDataService() {
		logger.info("API request received to start rollup data service");
		rollupDataService.startRollupDataService();
		return ResponseEntity.ok(true);

	}

}
