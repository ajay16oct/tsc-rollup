package com.logicladder.tscrollup.service;

import java.time.LocalTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.logicladder.tscrollup.DTO.EntityRollupHolder;
import com.logicladder.tscrollup.model.DeviceParameterInfo;
import com.logicladder.tscrollup.model.Entities;
import com.logicladder.tscrollup.model.EntityDeviceMapping;
import com.logicladder.tscrollup.model.EntityDeviceMappingProperties;
import com.logicladder.tscrollup.model.Layout;
import com.logicladder.tscrollup.model.RollupConfigurationStd;
import com.logicladder.tscrollup.model.RollupRunConfiguration;
import com.logicladder.tscrollup.repository.EntityDeviceMappingRepository;
import com.logicladder.tscrollup.repository.LayoutRepository;
import com.logicladder.tscrollup.repository.RollupConfigurationStdRepository;
import com.logicladder.tscrollup.repository.RollupRunConfigurationRepository;
import com.logicladder.tscrollup.util.Constants;

@Service
//@Component
public class EntitySyncService {

	Logger logger = LoggerFactory.getLogger(EntitySyncService.class);

	@Autowired
	private RollupRunConfigurationRepository rollupRunConfigurationRepository;

	@Autowired
	private RollupConfigurationStdRepository rollupConfigStdRepo;

	@Autowired
	private EntityDeviceMappingRepository entityDeviceMappingRepository;

	@Autowired
	private LayoutRepository layoutRepo;

	@Autowired
	TSDBFactory tsdbFactory;

//	@Scheduled(cron = "${cron_value_entity_sync}")
	public void syncEntitiesRollupRunConfiguration() {
		List<RollupConfigurationStd> rollupConfigsStd = rollupConfigStdRepo.findAllByStatus(Constants.ACTIVE_STATUS);
		logger.info("Active configurations found : " + rollupConfigsStd.size());
		List<Layout> layouts = layoutRepo.findAllByStatus(Constants.ACTIVE_STATUS);
		logger.info("Number of Active Layouts Found : " + layouts.size());
		if (layouts != null) {
			for (Layout layout : layouts) {
				List<Entities> entities = layout.getEntities();
				for (RollupConfigurationStd rollupConfigStd : rollupConfigsStd) {
					logger.info(
							" Started processing rollup for Layout Id : " + layout.getId() + " total entitites found : "
									+ entities.size() + " Config Std Id : " + rollupConfigStd.getId());
					processRollupEntity(entities, rollupConfigStd);

				}

			}
		}
	}

	public void processRollupEntity(List<Entities> entities, RollupConfigurationStd rollupConfigStd) {

		Map<Long, Entities> leafMap = entities.stream().collect(Collectors.toMap(Entities::getId, Function.identity()));

		for (Entities entity : entities) {
			logger.info("Checking pre-process rollup for entity id : " + entity.getId());
			if (entity.getParent() == null) {
				leafMap.remove(entity.getId());
				continue;
			}
			leafMap.remove(entity.getParent().getId());
		}
		Map<Long, EntityRollupHolder> entityHolderMap = new HashMap<>();
		for (Entities leafEntity : leafMap.values()) {
			preProcessLayoutEntities(leafEntity, 1, false, false, rollupConfigStd.getParamStd().getId(),
					entityHolderMap);
		}

		List<EntityRollupHolder> entityHolderList = entityHolderMap.values().stream().collect(Collectors.toList());

		logger.info("Entity Holder List size : " + entityHolderList.size());

		Collections.sort(entityHolderList);

		for (EntityRollupHolder entityHolder : entityHolderList) {
			Set<String> sourceLoadSet = getSourceOrLoad(entityHolder, rollupConfigStd);
			String rollupSource = getRollupSource(entityHolder, rollupConfigStd);
			for (String sourceOrLoad : sourceLoadSet) {
				RollupRunConfiguration rollupRunConfiguration = createRollupRunConfiguration(entityHolder,
						rollupConfigStd, sourceOrLoad, rollupSource);

				if (checkRollupRunConfigurationExists(rollupRunConfiguration)) {
					logger.info("Inserting new Rollup Config for entity ID : " + rollupRunConfiguration.getEntityId());
					rollupRunConfigurationRepository.save(rollupRunConfiguration);
					createAndPostTSDBMetric(rollupRunConfiguration);
				}
			}

		}
	}

	private String getRollupSource(EntityRollupHolder entityHolder, RollupConfigurationStd rollupConfigStd) {

		String rollupSrc = null;
		if (!rollupConfigStd.getIntervalKey().equalsIgnoreCase(Constants.HOUR_INTERVAL)) {
			rollupSrc = Constants.ROLLUP_SRC_ROLLUP;
		} else {
			rollupSrc = entityHolder.isRollupFromDevice() ? Constants.ROLLUP_SRC_DEVICE
					: Constants.ROLLUP_SRC_CHILDROLLUP;
		}
		return rollupSrc;

	}

	private Set<String> getSourceOrLoad(EntityRollupHolder entityRollupHolder, RollupConfigurationStd rollupConfigStd) {
		Set<String> sourceOrLoadSet = new HashSet<>();

		if (!entityRollupHolder.isRollupFromDevice() && entityRollupHolder.isRollupRequired()) {
			List<Entities> childEntities = entityRollupHolder.getEntity().getChildren();
			if (childEntities != null) {

				for (Entities childEntity : childEntities) {
					logger.debug("Validating Source or Load from child entity ID " + childEntity.getId());
					List<RollupRunConfiguration> childRollupConfigurations = rollupRunConfigurationRepository
							.findByEntityIdAndStatusAndRollupIntervalKey(childEntity.getId(), Constants.ACTIVE_STATUS,
									rollupConfigStd.getIntervalKey());
					if (childRollupConfigurations == null) {
						continue;
					}
					for (RollupRunConfiguration childRollupConfiguration : childRollupConfigurations) {
						sourceOrLoadSet.add(childRollupConfiguration.getSourceLoad());

					}
				}
			}

		}

		if (entityRollupHolder.isRollupFromDevice() && entityRollupHolder.isRollupRequired()) {
			List<EntityDeviceMapping> entityRollupDeviceMappings = entityDeviceMappingRepository
					.findByEntities_IdAndPropertiesIsNotEmpty(entityRollupHolder.getEntity().getId());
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

	private void preProcessLayoutEntities(Entities entity, int order, boolean isRollupRequired,
			boolean isRollupFromDevice, Long rollupConfigStdParamId, Map<Long, EntityRollupHolder> entityHolderMap) {

		isRollupFromDevice = rollupParameterExistsInEntity(entity.getId(), rollupConfigStdParamId);
		EntityRollupHolder entityRollupHolder = entityHolderMap.get(entity.getId());

		if (isRollupFromDevice || isRollupRequired) {
			if (!isRollupRequired) {
				isRollupRequired = true;
			}

			if (entityRollupHolder == null) {
				entityRollupHolder = new EntityRollupHolder(entity, isRollupRequired, order, isRollupFromDevice);
				entityHolderMap.put(entity.getId(), entityRollupHolder);

			} else {
				if (order > entityRollupHolder.getOrder()) {
					entityRollupHolder.setOrder(order);
				}
				if (!entityRollupHolder.isRollupRequired()) {
					entityRollupHolder.setRollupRequired(isRollupRequired);
				}
			}
		}
		Entities parentEntity = entity.getParent();
		if (parentEntity != null) {
			preProcessLayoutEntities(parentEntity, ++order, isRollupRequired, isRollupFromDevice,
					rollupConfigStdParamId, entityHolderMap);
		}

	}

	private void createAndPostTSDBMetric(RollupRunConfiguration rollupRunConfiguration) {
		String rollupMetric = TSDBFactory.generateTSDBMetric(rollupRunConfiguration.getOrgId(),
				rollupRunConfiguration.getParameterStd().getParamKey(), rollupRunConfiguration.getRollupIntervalKey(),
				null);
		JSONArray jsonArray = new JSONArray();

		JSONObject jsonObject = new JSONObject();
		JSONObject tags = new JSONObject();

		jsonObject.put("stdParam", rollupRunConfiguration.getParameterStd().getParamKey());
		jsonObject.put("timestamp", LocalTime.now());
		jsonObject.put("data", 0);

		tags.put("orgId", -1);
		tags.put("entityId", -1);

		jsonObject.put("metric", rollupMetric);

		jsonObject.put("metric", rollupMetric);
		jsonObject.put("tags", tags);
		jsonArray.put(jsonObject);

		boolean persistToTSDB = tsdbFactory.persistDataToTSDB(jsonArray);

		if (persistToTSDB) {
			logger.info("Metric Created for TSDB : " + rollupMetric);
		} else {
			logger.error("Error Creating metric on TSDB : " + rollupMetric);
		}
	}

	private boolean rollupParameterExistsInEntity(Long entityId, Long rollupParamStdId) {
		List<EntityDeviceMapping> attachedDevices = entityDeviceMappingRepository
				.findByEntities_IdAndPropertiesIsNotEmpty(entityId);

		for (EntityDeviceMapping attachedDevice : attachedDevices) {
			List<DeviceParameterInfo> deviceParams = attachedDevice.getDevice().getDeviceParameterList();

			if (deviceParams.stream()
					.anyMatch(deviceParam -> deviceParam.getParameterStd().getId().equals(rollupParamStdId))) {
				return true;
			}
		}

		return false;
	}

	private RollupRunConfiguration createRollupRunConfiguration(EntityRollupHolder entityHolder,
			RollupConfigurationStd rollupConfigStd, String sourceOrLoad, String rollupSource) {

		RollupRunConfiguration rollupRunConfiguration = new RollupRunConfiguration();

		rollupRunConfiguration.setOrgId(entityHolder.getEntity().getOrgId());
		rollupRunConfiguration.setEntityId(entityHolder.getEntity().getId());
		rollupRunConfiguration.setLayoutId(entityHolder.getEntity().getLayoutId());
		rollupRunConfiguration.setRollupConfigStd(rollupConfigStd);
		rollupRunConfiguration.setParameterStd(rollupConfigStd.getParamStd());
		rollupRunConfiguration.setRollupIntervalKey(rollupConfigStd.getIntervalKey());
		rollupRunConfiguration.setOrder(entityHolder.getOrder());
		rollupRunConfiguration.setRollupSrc(rollupSource);
		rollupRunConfiguration.setSourceLoad(sourceOrLoad);
		rollupRunConfiguration.setStatus(Constants.ACTIVE_STATUS);
		if (rollupConfigStd.getIntervalKey().equalsIgnoreCase(Constants.SHIFT)) {
			rollupRunConfiguration.setShiftData(rollupRunConfiguration.getShiftData());
		}

		return rollupRunConfiguration;
	}

	private boolean checkRollupRunConfigurationExists(RollupRunConfiguration rollupRunConfiguration) {
		return rollupRunConfigurationRepository
				.findByEntityIdAndLayoutIdAndRollupConfigStd_IdAndSourceLoadAndOrderAndRollupIntervalKeyAndStatus(
						rollupRunConfiguration.getEntityId(), rollupRunConfiguration.getLayoutId(),
						rollupRunConfiguration.getRollupConfigStd().getId(), rollupRunConfiguration.getSourceLoad(),
						rollupRunConfiguration.getOrder(), rollupRunConfiguration.getRollupIntervalKey(),
						Constants.ACTIVE_STATUS)
				.isEmpty();
	}

}
