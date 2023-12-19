package com.logicladder.tscrollup.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Component
public class RollupService {
	Logger logger = LoggerFactory.getLogger(RollupService.class);

	@Autowired
	private DeviceParameterSyncService deviceSyncService;

	@Autowired
	private EntitySyncService entitySyncService;

	@Autowired
	private RollupDataService dataService;

	@Scheduled(cron = "${cron_value}")
	public void sycEntityandDevicesData() {
		logger.debug("Loading Entity table to sync with RollupRunConfig");
		entitySyncService.syncEntitiesRollupRunConfiguration();
		
		logger.debug("Syncing Device attached to Entities for Rollup process");
		deviceSyncService.insertDeviceForEntities();
		
		logger.info("Generating Rollup for Entities");
		dataService.processEntityData();
	}

}
