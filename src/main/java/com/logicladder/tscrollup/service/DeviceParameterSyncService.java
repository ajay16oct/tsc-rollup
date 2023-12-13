package com.logicladder.tscrollup.service;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.logicladder.tscrollup.model.Device;
import com.logicladder.tscrollup.model.DeviceParameterInfo;
import com.logicladder.tscrollup.model.EntityDeviceMapping;
import com.logicladder.tscrollup.model.RollupEntityDeviceMapping;
import com.logicladder.tscrollup.model.RollupRunConfiguration;
import com.logicladder.tscrollup.repository.EntityDeviceMappingRepository;
import com.logicladder.tscrollup.repository.RollupEntityDeviceParamMappingRepository;
import com.logicladder.tscrollup.repository.RollupRunConfigurationRepository;
import com.logicladder.tscrollup.util.Constants;

@Service
public class DeviceParameterSyncService {

	@Autowired
	private RollupRunConfigurationRepository rollupRunConfigurationRepository;

	@Autowired
	private EntityDeviceMappingRepository entityDeviceMappingRepository;

	@Autowired
	private RollupEntityDeviceParamMappingRepository rollupEntityDeviceMappingRepository;

	public void insertDeviceForEntities() {

		List<RollupRunConfiguration> rollupRunConfigurations = rollupRunConfigurationRepository
				.findAllByStatus(Constants.ACTIVE_STATUS);

		for (RollupRunConfiguration rollupRunConfiguration : rollupRunConfigurations) {
			List<EntityDeviceMapping> entityDeviceMappings = entityDeviceMappingRepository
					.findByEntityIdAndPropertiesIsNotEmpty(rollupRunConfiguration.getEntityId());
			if (entityDeviceMappings != null) {
				for (EntityDeviceMapping entityDeviceMapping : entityDeviceMappings) {
					boolean exists = false;
					Device device = entityDeviceMapping.getDevice();
					List<DeviceParameterInfo> parameters = device.getDeviceParameterList();
					for (DeviceParameterInfo parameter : parameters) {
						if (parameter.getParameterStd().isCounter()) {
							exists = rollupEntityDeviceMappingRepository.existsByDeviceIdAndParameterStdId(
									entityDeviceMapping.getDevice().getId(), parameter.getParameterStd().getId());
						}
						if (!exists) {
							RollupEntityDeviceMapping rollupEntityDeviceMapping = new RollupEntityDeviceMapping();
							
							rollupEntityDeviceMapping.setRollupConfig(rollupRunConfiguration.getId());
							rollupEntityDeviceMapping.setDeviceId(entityDeviceMapping.getDevice().getId());
							rollupEntityDeviceMapping.setDeviceFirstDataAt(device.getFirstDataAt());

							rollupEntityDeviceMappingRepository.save(rollupEntityDeviceMapping);
						}

					}
				}

			}

		}
	}

}
