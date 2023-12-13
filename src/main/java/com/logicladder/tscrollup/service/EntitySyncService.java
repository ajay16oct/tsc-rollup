package com.logicladder.tscrollup.service;

import java.util.List;
import java.util.Optional;

import javax.transaction.Transactional;

import org.springframework.beans.factory.annotation.Autowired;

import com.logicladder.tscrollup.model.Entity;
import com.logicladder.tscrollup.model.EntityDeviceMapping;
import com.logicladder.tscrollup.model.EntityDeviceMappingProperties;
import com.logicladder.tscrollup.model.RollupConfigurationStd;
import com.logicladder.tscrollup.model.RollupRunConfiguration;
import com.logicladder.tscrollup.repository.EntityDeviceMappingRepository;
import com.logicladder.tscrollup.repository.EntityRepository;
import com.logicladder.tscrollup.repository.RollupConfigurationStdRepository;
import com.logicladder.tscrollup.repository.RollupRunConfigurationRepository;
import com.logicladder.tscrollup.util.Constants;

public class EntitySyncService {

	@Autowired
	private EntityRepository entityRepository;

	@Autowired
	private RollupRunConfigurationRepository rollupRunConfigurationRepository;

	@Autowired
	private RollupConfigurationStdRepository rollupConfigStdRepo;

	@Autowired
	private EntityDeviceMappingRepository entityDeviceMappingRepository;

	@Transactional
	public void syncEntitiesRollupRunConfiguration() {
		List<RollupConfigurationStd> rollupConfigsStd = rollupConfigStdRepo.findAllByStatus(Constants.ACTIVE_STATUS);
		List<Entity> entities = entityRepository.findAllByStatusAndIsRollupCalculation(Constants.ACTIVE_STATUS, true);

		for (Entity entity : entities) {
			boolean entityAlreadyExists = rollupRunConfigurationRepository
					.existsByOrgIdAndEntityIdAndLayoutId(entity.getOrgId(), entity.getId(), entity.getLayoutId());

			if (entityAlreadyExists) {
				continue;
				// TODO: Check if any changes made
			}

			boolean notLeafNode = entityRepository.existsByParentId(entity.getId());
			boolean isDeviceAttached = entityDeviceMappingRepository
					.existsByEntityIdAndPropertiesIsNotEmpty(entity.getId());

			if (isDeviceAttached && !notLeafNode) {
				for (RollupConfigurationStd rollupConfigStd : rollupConfigsStd) {
					// TODO: Check if Parameter Exists in Entity

					String sourceOrLoad = getSourceOrLoad(entity.getId(), false);
					RollupRunConfiguration rollupRunConfiguration = createRollupRunConfiguration(entity,
							rollupConfigStd, sourceOrLoad, Constants.ROLLUP_SRC_DEVICE);

					if (checkRollupRunConfigurationAvailable(rollupRunConfiguration)) {
						rollupRunConfigurationRepository.save(rollupRunConfiguration);
					} else {
						continue;
					}
				}
			}

			if (isDeviceAttached && notLeafNode) {
				boolean fromRollup = isFromRollup(entity.getId());
				String sourceOrLoad = getSourceOrLoad(entity.getId(), fromRollup);

				for (RollupConfigurationStd rollupConfigStd : rollupConfigsStd) {
					RollupRunConfiguration rollupRunConfiguration = createRollupRunConfiguration(entity,
							rollupConfigStd, sourceOrLoad, Constants.ROLLUP_SRC_CHILDROLLUP);

					if (checkRollupRunConfigurationAvailable(rollupRunConfiguration)) {
						rollupRunConfigurationRepository.save(rollupRunConfiguration);
					} else {
						continue;
					}
				}
			}

			if (!isDeviceAttached && notLeafNode) {
				String sourceOrLoad = getSourceOrLoad(entity.getId(), true);

				for (RollupConfigurationStd rollupConfigStd : rollupConfigsStd) {
					RollupRunConfiguration rollupRunConfiguration = createRollupRunConfiguration(entity,
							rollupConfigStd, sourceOrLoad, Constants.ROLLUP_SRC_CHILDROLLUP);

					if (checkRollupRunConfigurationAvailable(rollupRunConfiguration)) {
						rollupRunConfigurationRepository.save(rollupRunConfiguration);
					} else {
						continue;
					}
				}
			}

			if (!isDeviceAttached && !notLeafNode) {
				continue;
			}
		}
	}

	private RollupRunConfiguration createRollupRunConfiguration(Entity entity, RollupConfigurationStd rollupConfigStd,
			String sourceOrLoad, String rollupSource) {

		RollupRunConfiguration rollupRunConfiguration = new RollupRunConfiguration();

		rollupRunConfiguration.setOrgId(entity.getOrgId());
		rollupRunConfiguration.setEntityId(entity.getId());
		rollupRunConfiguration.setLayoutId(entity.getLayoutId());
		rollupRunConfiguration.setRollupConfigStdId(rollupConfigStd.getId());
		rollupRunConfiguration.setParameterStdId(rollupConfigStd.getParamStdId());
		rollupRunConfiguration.setRollupIntervalKey(rollupConfigStd.getIntervalKey());
		rollupRunConfiguration.setOrder(getEntityOrder(entity.getId(), 1));
		rollupRunConfiguration.setRollupSrc(rollupSource);
		rollupRunConfiguration.setSourceOrLoad(sourceOrLoad);

		return rollupRunConfiguration;
	}

	private String getSourceOrLoad(Long entityId, boolean isRollup) {

		String sourceOrLoad = null;

		if (isRollup) {
			List<Entity> childEntities = entityRepository.findByParentId(entityId);
			for (Entity childEntity : childEntities) {
				RollupRunConfiguration childRollupConfiguration = rollupRunConfigurationRepository
						.findByEntityIdAndStatus(childEntity.getId(), Constants.ACTIVE_STATUS);
				sourceOrLoad = childRollupConfiguration.getSourceOrLoad();
			}

		}
		if (!isRollup) {
			List<EntityDeviceMapping> entityRollupDeviceMappings = entityDeviceMappingRepository
					.findByEntityIdAndPropertiesIsNotEmpty(entityId);
			for (EntityDeviceMapping entityRollupDeviceMapping : entityRollupDeviceMappings) {
				List<EntityDeviceMappingProperties> deviceMappedProperties = entityRollupDeviceMapping.getProperties();
				for (EntityDeviceMappingProperties deviceMappedProperty : deviceMappedProperties) {
					if (deviceMappedProperty.getKey().equalsIgnoreCase(Constants.SOURCE_OR_LOAD)) {
						sourceOrLoad = deviceMappedProperty.getValue();
					}

				}
			}

		}

		return sourceOrLoad;
	}

	private boolean checkRollupRunConfigurationAvailable(RollupRunConfiguration rollupRunConfiguration) {
		Optional<RollupRunConfiguration> existingRecord = rollupRunConfigurationRepository
				.findByOrgIdAndEntityIdAndLayoutIdAndRollupConfigStdIdAndParameterStdIdAndSourceOrLoadAndOrderAndRollupIntervalKeyAndRollupSrc(
						rollupRunConfiguration.getOrgId(), rollupRunConfiguration.getEntityId(),
						rollupRunConfiguration.getLayoutId(), rollupRunConfiguration.getRollupConfigStdId(),
						rollupRunConfiguration.getParameterStdId(), rollupRunConfiguration.getSourceOrLoad(),
						rollupRunConfiguration.getOrder(), rollupRunConfiguration.getRollupIntervalKey(),
						rollupRunConfiguration.getRollupSrc());

		if (existingRecord.isEmpty()) {
			return true;
		}
		return false;
	}

	private boolean isFromRollup(Long entityId) {
		List<Entity> entities = entityRepository.findByParentId(entityId);

		for (Entity entity : entities) {
			if (entity.isRollupCalculation()) {
				RollupRunConfiguration childEntity = rollupRunConfigurationRepository
						.findByEntityIdAndStatus(entity.getId(), Constants.ACTIVE_STATUS);
				if (childEntity == null) {
					continue;
				}
				if (childEntity.getRollupSrc().equalsIgnoreCase(Constants.ROLLUP_SRC_DEVICE)) {
					return false;
				} else if (childEntity.getRollupSrc().equalsIgnoreCase(Constants.ROLLUP_SRC_ROLLUP)
						|| childEntity.getRollupSrc().equalsIgnoreCase(Constants.ROLLUP_SRC_CHILDROLLUP)) {
					continue;
				}
			}
		}
		return true;
	}

	private int getEntityOrder(Long entityId, int currentLevel) {
		Entity entity = entityRepository.findById(entityId).orElse(null);

		if (entity.getParentId() == null) {
			return currentLevel;
		}

		return getEntityOrder(entity.getParentId(), currentLevel + 1);
	}

}
