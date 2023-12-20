package com.logicladder.tscrollup.service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.transaction.Transactional;

import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;

import com.logicladder.tscrollup.model.DeviceParameterInfo;
import com.logicladder.tscrollup.model.Entities;
import com.logicladder.tscrollup.model.EntityDeviceMapping;
import com.logicladder.tscrollup.model.EntityDeviceMappingProperties;
import com.logicladder.tscrollup.model.Layout;
import com.logicladder.tscrollup.model.RollupConfigurationStd;
import com.logicladder.tscrollup.model.RollupRunConfiguration;
import com.logicladder.tscrollup.repository.EntityDeviceMappingRepository;
import com.logicladder.tscrollup.repository.EntityRepository;
import com.logicladder.tscrollup.repository.LayoutRepository;
import com.logicladder.tscrollup.repository.RollupConfigurationStdRepository;
import com.logicladder.tscrollup.repository.RollupRunConfigurationRepository;
import com.logicladder.tscrollup.util.Constants;
import com.logicladder.tscrollup.util.TSDBFactory;

@Service
@Component
public class EntitySyncService {

	Logger logger = LoggerFactory.getLogger(EntitySyncService.class);

	@Autowired
	private EntityRepository entityRepository;

	@Autowired
	private RollupRunConfigurationRepository rollupRunConfigurationRepository;

	@Autowired
	private RollupConfigurationStdRepository rollupConfigStdRepo;

	@Autowired
	private EntityDeviceMappingRepository entityDeviceMappingRepository;

	@Autowired
	private LayoutRepository layoutRepo;

	@Autowired
	TSDBService tsdbService;

	@Transactional
	@Scheduled(cron = "${cron_value_entity_sync}")
	public void syncEntitiesRollupRunConfiguration() {
		List<RollupConfigurationStd> rollupConfigsStd = rollupConfigStdRepo.findAllByStatus(Constants.ACTIVE_STATUS);
		List<Layout> layouts = layoutRepo.findAllByStatus(Constants.ACTIVE_STATUS);

		for (Layout layout : layouts) {
			logger.info("Checking Rollup entity existence for layoutId" + layout.getId());
			List<Entities> entities = entityRepository.findAllByStatusAndLayoutId(Constants.ACTIVE_STATUS,
					layout.getId());

			for (Entities entity : entities) {
				logger.info("Checking rollup Config for entityId" + entity.getId());
				processEntity(entity, rollupConfigsStd);
			}
		}
	}

	private void processEntity(Entities entity, List<RollupConfigurationStd> rollupConfigsStd) {
		// Process child entities recursively
		List<Entities> childEntities = entityRepository.findByParentIdAndStatus(entity.getId(),
				Constants.ACTIVE_STATUS);
		if (!childEntities.isEmpty()) {
			for (Entities childEntity : childEntities) {
				processEntity(childEntity, rollupConfigsStd);
			}
		}
		
		boolean isDeviceAttached = entityDeviceMappingRepository
				.existsByEntityIdAndPropertiesIsNotEmpty(entity.getId());
		boolean notLeafNode = entityRepository.existsByParentId(entity.getId());

		if (!isDeviceAttached && !notLeafNode) {
			logger.debug("Skipping Rollup Generation for EntityId " + entity.getId()
					+ " as it is a leaf node with no device mapping property");
			return;
		}

		for (RollupConfigurationStd rollupConfigStd : rollupConfigsStd) {
			boolean isFromChildRollup = false;
			if (notLeafNode) {
				isFromChildRollup = isFromChildRollup(entity.getId(), rollupConfigStd);
			}

			Set<String> sourceOrLoad = getSourceOrLoad(entity.getId(), isFromChildRollup);

			if (!rollupParameterExistsInEntity(entity, rollupConfigStd)) {
				continue;
			}

			String rollupSrc = null;
			if (!rollupConfigStd.getIntervalKey().equalsIgnoreCase(Constants.HOUR_INTERVAL)) {
				rollupSrc = Constants.ROLLUP_SRC_ROLLUP;
			} else {
				rollupSrc = isFromChildRollup ? Constants.ROLLUP_SRC_CHILDROLLUP : Constants.ROLLUP_SRC_DEVICE;
			}
			for (String sourceOrLoadValue : sourceOrLoad) {
				RollupRunConfiguration rollupRunConfiguration = createRollupRunConfiguration(entity, rollupConfigStd,
						sourceOrLoadValue, rollupSrc);

				if (checkRollupRunConfigurationExists(rollupRunConfiguration)) {
					rollupRunConfigurationRepository.save(rollupRunConfiguration);
					createAndPostTSDBMetric(rollupRunConfiguration);
				}

			}

		}
	}

	private void createAndPostTSDBMetric(RollupRunConfiguration rollupRunConfiguration) {
		String rollupMetric = TSDBFactory.generateTSDBMetric(rollupRunConfiguration.getOrgId(),
				rollupRunConfiguration.getParameterStd().getLabel(), rollupRunConfiguration.getRollupIntervalKey(),
				null);
		JSONObject jsonObject = new JSONObject();
		jsonObject.put("metric", rollupMetric);
		tsdbService.postData(rollupMetric);
	}

	private boolean rollupParameterExistsInEntity(Entities entity, RollupConfigurationStd rollupConfigStd) {
		List<EntityDeviceMapping> attachedDevices = entityDeviceMappingRepository
				.findByEntityIdAndPropertiesIsNotEmpty(entity.getId());

		for (EntityDeviceMapping attachedDevice : attachedDevices) {
			List<DeviceParameterInfo> deviceParams = attachedDevice.getDevice().getDeviceParameterList();

			if (deviceParams.stream().anyMatch(deviceParam -> deviceParam.getParameterStd().getId()
					.equals(rollupConfigStd.getParamStd().getId()))) {
				return true;
			}
		}

		return false;
	}

	private RollupRunConfiguration createRollupRunConfiguration(Entities entity, RollupConfigurationStd rollupConfigStd,
			String sourceOrLoad, String rollupSource) {

		RollupRunConfiguration rollupRunConfiguration = new RollupRunConfiguration();

		rollupRunConfiguration.setOrgId(entity.getOrgId());
		rollupRunConfiguration.setEntityId(entity.getId());
		rollupRunConfiguration.setLayoutId(entity.getLayoutId());
		rollupRunConfiguration.setRollupConfigStd(rollupConfigStd);
		rollupRunConfiguration.setParameterStd(rollupConfigStd.getParamStd());
		rollupRunConfiguration.setRollupIntervalKey(rollupConfigStd.getIntervalKey());
		rollupRunConfiguration.setOrder(getEntityOrder(entity.getId(), 1));
		rollupRunConfiguration.setRollupSrc(rollupSource);
		rollupRunConfiguration.setSourceLoad(sourceOrLoad);
		if (rollupConfigStd.getIntervalKey().equalsIgnoreCase(Constants.SHIFT)) {
			rollupRunConfiguration.setShiftData(rollupRunConfiguration.getShiftData());
		}

		return rollupRunConfiguration;
	}

	private Set<String> getSourceOrLoad(Long entityId, boolean isRollup) {
		Set<String> sourceOrLoadSet = new HashSet<>();

		if (isRollup) {
			List<Entities> childEntities = entityRepository.findByParentIdAndStatus(entityId, Constants.ACTIVE_STATUS);
			for (Entities childEntity : childEntities) {
				RollupRunConfiguration childRollupConfiguration = rollupRunConfigurationRepository
						.findByEntityIdAndStatus(childEntity.getId(), Constants.ACTIVE_STATUS);
				sourceOrLoadSet.add(childRollupConfiguration.getSourceLoad());
			}
		}

		if (!isRollup) {
			List<EntityDeviceMapping> entityRollupDeviceMappings = entityDeviceMappingRepository
					.findByEntityIdAndPropertiesIsNotEmpty(entityId);
			for (EntityDeviceMapping entityRollupDeviceMapping : entityRollupDeviceMappings) {
				List<EntityDeviceMappingProperties> deviceMappedProperties = entityRollupDeviceMapping.getProperties();
				for (EntityDeviceMappingProperties deviceMappedProperty : deviceMappedProperties) {
					if (deviceMappedProperty.getKey().equalsIgnoreCase(Constants.SOURCE_OR_LOAD)) {
						sourceOrLoadSet.add(deviceMappedProperty.getValue());
					}
				}
			}
		}

		return sourceOrLoadSet;
	}

	private boolean checkRollupRunConfigurationExists(RollupRunConfiguration rollupRunConfiguration) {
		return rollupRunConfigurationRepository
				.findByOrgIdAndEntityIdAndLayoutIdAndRollupConfigStdIdAndParameterStdIdAndSourceLoadAndOrderAndRollupIntervalKeyAndRollupSrc(
						rollupRunConfiguration.getOrgId(), rollupRunConfiguration.getEntityId(),
						rollupRunConfiguration.getLayoutId(), rollupRunConfiguration.getRollupConfigStd(),
						rollupRunConfiguration.getParameterStd(), rollupRunConfiguration.getSourceLoad(),
						rollupRunConfiguration.getOrder(), rollupRunConfiguration.getRollupIntervalKey(),
						rollupRunConfiguration.getRollupSrc())
				.isEmpty();
	}

	private boolean isFromChildRollup(Long entityId, RollupConfigurationStd rollupConfigStd) {
		List<Entities> childEntities = entityRepository.findByParentIdAndStatus(entityId, Constants.ACTIVE_STATUS);
		boolean isFromChildRollup = false;
		for (Entities childEntity : childEntities) {
			if (!childEntity.isRollupCalculation()) {
				return false;
			}

			if (!rollupParameterExistsInEntity(childEntity, rollupConfigStd)) {
				continue;
			}

			List<RollupRunConfiguration> childEntityRollupConfigs = rollupRunConfigurationRepository
					.findByEntityIdAndStatusAndParameterStdId(childEntity.getId(), Constants.ACTIVE_STATUS,
							rollupConfigStd.getParamStd().getId());

			for (RollupRunConfiguration childEntityRollupConfig : childEntityRollupConfigs) {
				if (childEntityRollupConfig.getRollupSrc().equalsIgnoreCase(Constants.ROLLUP_SRC_DEVICE)
						|| childEntityRollupConfig.getRollupSrc().equalsIgnoreCase(Constants.ROLLUP_SRC_CHILDROLLUP)) {
					isFromChildRollup = true;
				}
			}

		}
		return isFromChildRollup;
	}

	private int getEntityOrder(Long entityId, int currentLevel) {
		Entities entity = entityRepository.findById(entityId).orElse(null);

		if (entity.getParentId() == null) {
			return currentLevel;
		}

		return getEntityOrder(entity.getParentId(), currentLevel + 1);
	}

}
