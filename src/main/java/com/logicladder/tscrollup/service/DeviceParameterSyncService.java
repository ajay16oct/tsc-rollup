package com.logicladder.tscrollup.service;

import java.util.List;

import javax.transaction.Transactional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;

import com.logicladder.tscrollup.model.Device;
import com.logicladder.tscrollup.model.DeviceParameterInfo;
import com.logicladder.tscrollup.model.EntityDeviceMapping;
import com.logicladder.tscrollup.model.ParameterLastArrived;
import com.logicladder.tscrollup.model.RollupEntityDeviceMapping;
import com.logicladder.tscrollup.model.RollupRunConfiguration;
import com.logicladder.tscrollup.repository.EntityDeviceMappingRepository;
import com.logicladder.tscrollup.repository.ParameterLastArrivedRepository;
import com.logicladder.tscrollup.repository.RollupEntityDeviceMappingRepository;
import com.logicladder.tscrollup.repository.RollupRunConfigurationRepository;
import com.logicladder.tscrollup.util.Constants;

@Service
@Component
public class DeviceParameterSyncService {

	Logger logger = LoggerFactory.getLogger(DeviceParameterSyncService.class);

	@Autowired
	private RollupRunConfigurationRepository rollupRunConfigurationRepository;

	@Autowired
	private EntityDeviceMappingRepository entityDeviceMappingRepository;

	@Autowired
	private RollupEntityDeviceMappingRepository rollupEntityDeviceMappingRepository;

	@Autowired
	ParameterLastArrivedRepository parameterLastArrivedRepo;

	@Scheduled(cron = "${cron_value_device_sync}")
	@Transactional
	public void insertDeviceForEntities() {

		List<RollupRunConfiguration> rollupRunConfigurations = rollupRunConfigurationRepository
				.findAllByStatus(Constants.ACTIVE_STATUS);

		for (RollupRunConfiguration rollupRunConfiguration : rollupRunConfigurations) {
			logger.info("Creating Rollup Device mapping for rollup config Id" + rollupRunConfiguration.getId());
			List<EntityDeviceMapping> entityDeviceMappings = entityDeviceMappingRepository
					.findByEntityIdAndPropertiesIsNotEmpty(rollupRunConfiguration.getEntityId());
			if (entityDeviceMappings != null) {
				for (EntityDeviceMapping entityDeviceMapping : entityDeviceMappings) {
					boolean exists = false;
					Device device = entityDeviceMapping.getDevice();
					List<DeviceParameterInfo> parameters = device.getDeviceParameterList();
					for (DeviceParameterInfo parameter : parameters) {
						if (parameter.getParameterStd().isCounter()) {
							exists = rollupEntityDeviceMappingRepository.existsByDeviceIdAndRollupConfigId(
									entityDeviceMapping.getDevice().getId(), rollupRunConfiguration.getId());
							if (exists) {
								logger.info(
										"Skipping to add device due to rollup params not available" + device.getId());
								continue;
							}
						}
						if (!exists) {
							RollupEntityDeviceMapping rollupEntityDeviceMapping = new RollupEntityDeviceMapping();

							ParameterLastArrived paramLastArrived = parameterLastArrivedRepo
									.findByDeviceParamInfoId(parameter.getId());

							rollupEntityDeviceMapping.setRollupConfigId(rollupRunConfiguration.getId());
							rollupEntityDeviceMapping.setDeviceId(entityDeviceMapping.getDevice().getId());
							rollupEntityDeviceMapping.setDeviceParamLastDataAt(paramLastArrived.getLastArrivedAt());

							rollupEntityDeviceMappingRepository.save(rollupEntityDeviceMapping);

							logger.info("Added device to entity device map" + device.getId());
						}

					}
				}

			}

		}
	}

}
