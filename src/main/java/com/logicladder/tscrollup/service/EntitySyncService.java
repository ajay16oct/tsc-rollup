package com.logicladder.tscrollup.service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.HashMap;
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

import com.logicladder.tscrollup.DTO.EntityRollupHolderDTO;
import com.logicladder.tscrollup.model.DeviceParameterInfo;
import com.logicladder.tscrollup.model.Entities;
import com.logicladder.tscrollup.model.EntityDeviceMapping;
import com.logicladder.tscrollup.model.EntityDeviceMappingProperties;
import com.logicladder.tscrollup.model.Layout;
import com.logicladder.tscrollup.model.RollupConfigurationStd;
import com.logicladder.tscrollup.model.RollupRunConfiguration;
import com.logicladder.tscrollup.model.ShiftData;
import com.logicladder.tscrollup.repository.EntityDeviceMappingRepository;
import com.logicladder.tscrollup.repository.LayoutRepository;
import com.logicladder.tscrollup.repository.RollupConfigurationStdRepository;
import com.logicladder.tscrollup.repository.RollupRunConfigurationRepository;
import com.logicladder.tscrollup.repository.ShiftDataRepository;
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
	private ShiftDataRepository shiftDataRepository;

	@Autowired
	TSDBFactory tsdbFactory;

//	@Scheduled(cron = "${cron_value_entity_sync}")
	public void syncEntitiesRollupRunConfiguration() {
		List<RollupConfigurationStd> rollupConfigStdList = rollupConfigStdRepo.findAllByStatus(Constants.ACTIVE_STATUS);
		logger.debug("Active configurations found : " + rollupConfigStdList.size());
		List<Layout> layoutList = layoutRepo.findAllByStatus(Constants.ACTIVE_STATUS);
		logger.debug("Number of Active Layouts Found : " + layoutList.size());
		if (layoutList != null) {
			for (Layout layout : layoutList) {
				List<Entities> entities = layout.getEntities();
				for (RollupConfigurationStd rollupConfigStd : rollupConfigStdList) {
					logger.info(
							" Started processing rollup for Layout Id : " + layout.getId() + " total found entities : "
									+ entities.size() + " For Rollup Config Std ID : " + rollupConfigStd.getId());
					processRollupEntity(entities, rollupConfigStd);

				}
			}
		}
	}

	public void processRollupEntity(List<Entities> entities, RollupConfigurationStd rollupConfigStd) {

		Map<Long, Entities> leafMap = entities.stream().collect(Collectors.toMap(Entities::getId, Function.identity()));

		for (Entities entity : entities) {
			if (entity.getParent() == null) {
				leafMap.remove(entity.getId());
				continue;
			}
			leafMap.remove(entity.getParent().getId());
		}
		Map<Long, EntityRollupHolderDTO> entityHolderMap = new HashMap<>();
		for (Entities leafEntity : leafMap.values()) {
			logger.info("Checking pre-process rollup for leaf entity id : " + leafEntity.getId());

			preProcessLayoutEntities(leafEntity, 1, false, false, false, false, null, rollupConfigStd, entityHolderMap);
		}

		List<EntityRollupHolderDTO> entityHolderList = entityHolderMap.values().stream().collect(Collectors.toList());

		if (!entityHolderList.isEmpty()) {
			logger.info("Entity Holder List size : " + entityHolderList.size());

			Collections.sort(entityHolderList);

			for (EntityRollupHolderDTO entityHolder : entityHolderList) {
				createRollupRunConfiguration(entityHolder, rollupConfigStd);
			}
		}
	}

	private void createRollupRunConfiguration(EntityRollupHolderDTO entityHolder,
			RollupConfigurationStd rollupConfigStd) {

		String rollupSource = getRollupSource(entityHolder, rollupConfigStd);
		logger.info("Processing entity : " + entityHolder.getEntity().getId() + " for rollup source " + rollupSource);

		if (entityHolder.isSource()) {
			createRollupRunConfiguration(entityHolder, rollupConfigStd, Constants.SOURCE, rollupSource);
		}

		if (entityHolder.isLoad()) {
			createRollupRunConfiguration(entityHolder, rollupConfigStd, Constants.LOAD, rollupSource);
		}

	}

	private String getRollupSource(EntityRollupHolderDTO entityHolder, RollupConfigurationStd rollupConfigStd) {

		String rollupSrc = null;
		if (rollupConfigStd.getIntervalKey().equalsIgnoreCase(Constants.DAY_INTERVAL)
				|| rollupConfigStd.getIntervalKey().equalsIgnoreCase(Constants.MONTH_INTERVAL)
				|| rollupConfigStd.getIntervalKey().equalsIgnoreCase(Constants.YEAR_INTERVAL)) {
			rollupSrc = Constants.ROLLUP_SRC_ROLLUP;
		} else {
			rollupSrc = entityHolder.isRollupFromDevice() ? Constants.ROLLUP_SRC_DEVICE
					: Constants.ROLLUP_SRC_CHILDROLLUP;
		}
		return rollupSrc;

	}

	private void preProcessLayoutEntities(Entities entity, int order, boolean isRollupRequired,
			boolean isRollupFromDevice, boolean isSource, boolean isLoad, ShiftData shiftData,
			RollupConfigurationStd rollupConfigStd, Map<Long, EntityRollupHolderDTO> entityHolderMap) {

		isRollupFromDevice = rollupParameterExistsInEntity(entity.getId(), rollupConfigStd.getParamStd().getId());

		EntityRollupHolderDTO entityRollupHolder = entityHolderMap.get(entity.getId());

		if (isRollupFromDevice || isRollupRequired) {

			if (!isRollupRequired) {
				isRollupRequired = true;
			}

			if (isRollupFromDevice) {

				Map<String, Boolean> sourceLoadMap = getSourceOrLoad(entity);

				if (sourceLoadMap.containsKey(Constants.SOURCE)) {
					isSource = sourceLoadMap.get(Constants.SOURCE);
				}

				if (sourceLoadMap.containsKey(Constants.LOAD)) {
					isLoad = sourceLoadMap.get(Constants.LOAD);
				}

			}

			if (rollupConfigStd.getIntervalKey().equalsIgnoreCase(Constants.SHIFT_INTERVAL) && shiftData == null) {
				processShiftDataList(entity, order, isRollupRequired, isRollupFromDevice, isSource, isLoad,
						entityHolderMap);
			} else if (entityRollupHolder == null) {
				entityRollupHolder = createEntityRollupHolder(entity, isRollupRequired, order, isRollupFromDevice,
						isSource, isLoad, shiftData);
				entityHolderMap.put(entity.getId(), entityRollupHolder);
			} else {
				if (order > entityRollupHolder.getOrder()) {
					entityRollupHolder.setOrder(order);
					logger.debug("Updating Order for entity ID : " + entityRollupHolder.getEntity().getId());
				}

				if (!entityRollupHolder.isRollupRequired()) {
					entityRollupHolder.setRollupRequired(isRollupRequired);
					logger.debug("Updating rollupRequired for entity ID : " + entityRollupHolder.getEntity().getId());
				}

				if (!entityRollupHolder.isLoad()) {
					entityRollupHolder.setLoad(isLoad);
					logger.debug("Updating is Load meter available for entity ID : "
							+ entityRollupHolder.getEntity().getId());
				}

				if (!entityRollupHolder.isSource()) {
					entityRollupHolder.setSource(isSource);
					logger.debug("Updating is source meter available for entity ID : "
							+ entityRollupHolder.getEntity().getId());
				}

			}
		}
		Entities parentEntity = entity.getParent();
		if (parentEntity != null) {
			preProcessLayoutEntities(parentEntity, ++order, isRollupRequired, isRollupFromDevice, isSource, isLoad,
					shiftData, rollupConfigStd, entityHolderMap);
		}

	}

	private void processShiftDataList(Entities entity, int order, boolean isRollupRequired, boolean isRollupFromDevice,
			boolean isSource, boolean isLoad, Map<Long, EntityRollupHolderDTO> entityHolderMap) {

		List<ShiftData> shiftList = shiftDataRepository.findByOrgID(entity.getOrgId());
		if (shiftList.isEmpty()) {
			logger.debug("No Shift available for org Id : " + entity.getOrgId());
			return;
		}
		for (ShiftData shift : shiftList) {
			EntityRollupHolderDTO entityRollupHolder = createEntityRollupHolder(entity, isRollupRequired, order,
					isRollupFromDevice, isSource, isLoad, shift);
			entityHolderMap.put(entity.getId(), entityRollupHolder);
		}
	}

	private EntityRollupHolderDTO createEntityRollupHolder(Entities entity, boolean isRollupRequired, int order,
			boolean isRollupFromDevice, boolean isSource, boolean isLoad, ShiftData shiftData) {
		return new EntityRollupHolderDTO(entity, isRollupRequired, order, isRollupFromDevice, isSource, isLoad,
				shiftData);
	}

	private Map<String, Boolean> getSourceOrLoad(Entities entity) {
		Map<String, Boolean> sourceLoadMap = new HashMap<>();
		boolean foundSource = false;
		boolean foundLoad = false;

		List<EntityDeviceMapping> entityRollupDeviceMappings = entityDeviceMappingRepository
				.findByEntities_IdAndPropertiesIsNotEmpty(entity.getId());

		if (entityRollupDeviceMappings != null) {
			for (EntityDeviceMapping entityRollupDeviceMapping : entityRollupDeviceMappings) {
				List<EntityDeviceMappingProperties> deviceMappedProperties = entityRollupDeviceMapping.getProperties();

				for (EntityDeviceMappingProperties deviceMappedProperty : deviceMappedProperties) {

					if (deviceMappedProperty.getKey().equalsIgnoreCase(Constants.SOURCE_OR_LOAD)) {

						if (deviceMappedProperty.getValue().equalsIgnoreCase(Constants.SOURCE) && !foundSource) {
							sourceLoadMap.put(Constants.SOURCE, true);
							foundSource = true;
						}

						if (deviceMappedProperty.getValue().equalsIgnoreCase(Constants.LOAD) && !foundLoad) {
							sourceLoadMap.put(Constants.LOAD, true);
							foundLoad = true;
						}
					}
				}
			}
		}

		return sourceLoadMap;
	}

	private void createAndPostTSDBMetric(RollupRunConfiguration rollupRunConfiguration) {
		String rollupMetric = TSDBFactory.generateTSDBMetric(rollupRunConfiguration.getOrgId(),
				rollupRunConfiguration.getParameterStd().getParamKey(), rollupRunConfiguration.getIntervalKey());
		JSONArray jsonArray = new JSONArray();

		JSONObject jsonObject = new JSONObject();
		JSONObject tags = new JSONObject();

		jsonObject.put("stdParam", rollupRunConfiguration.getParameterStd().getParamMetric());
		jsonObject.put("timestamp", LocalDateTime.now().atZone(ZoneId.of("UTC")).toInstant().toEpochMilli());
		jsonObject.put("value", 0l);
		jsonObject.put("metric", rollupMetric);

		tags.put("entityId", String.valueOf(-1));
		jsonObject.put("tags", tags);

		jsonArray.put(jsonObject);

		boolean persistToTSDB = tsdbFactory.persistDataToTSDB(jsonArray);

		if (persistToTSDB) {
			logger.info("Metric Created for TSDB : " + jsonArray);
		} else {
			logger.error("Error Creating metric on TSDB : " + jsonArray);
		}
	}

	private boolean rollupParameterExistsInEntity(Long entityId, Long rollupParamStdId) {
		List<EntityDeviceMapping> attachedDeviceList = entityDeviceMappingRepository
				.findByEntities_IdAndPropertiesIsNotEmpty(entityId);
		if (!attachedDeviceList.isEmpty()) {
			logger.info("Devices found for entity ID : " + entityId + " with size :  " + attachedDeviceList.size());
			for (EntityDeviceMapping attachedDevice : attachedDeviceList) {
				Set<DeviceParameterInfo> deviceParams = attachedDevice.getDevice().getDeviceParameterList();

				if (deviceParams.stream()
						.anyMatch(deviceParam -> deviceParam.getParameterStd().getId().equals(rollupParamStdId))) {
					return true;
				}
			}
		}
		return false;

	}

	private void createRollupRunConfiguration(EntityRollupHolderDTO entityHolder,
			RollupConfigurationStd rollupConfigStd, String sourceOrLoad, String rollupSource) {

		RollupRunConfiguration rollupRunConfiguration = new RollupRunConfiguration();

		rollupRunConfiguration.setOrgId(entityHolder.getEntity().getOrgId());
		rollupRunConfiguration.setEntityId(entityHolder.getEntity().getId());
		rollupRunConfiguration.setLayoutId(entityHolder.getEntity().getLayoutId());
		rollupRunConfiguration.setRollupConfigStd(rollupConfigStd);
		rollupRunConfiguration.setParameterStd(rollupConfigStd.getParamStd());
		rollupRunConfiguration.setRollupIntervalKey(rollupConfigStd.getRollupIntervalKey());
		rollupRunConfiguration.setIntervalKey(rollupConfigStd.getIntervalKey());
		rollupRunConfiguration.setIntervalOrder(rollupConfigStd.getIntervalOrder());
		rollupRunConfiguration.setTimezone(entityHolder.getEntity().getRootOrg().getTimeZone());
		rollupRunConfiguration.setParentEntityId(
				(entityHolder.getEntity().getParent() != null) ? entityHolder.getEntity().getParent().getId() : null);
		rollupRunConfiguration.setProcessOrder(entityHolder.getOrder());
		rollupRunConfiguration.setRollupSrc(rollupSource);
		rollupRunConfiguration.setSourceLoad(sourceOrLoad);
		rollupRunConfiguration.setStatus(Constants.ACTIVE_STATUS);
		rollupRunConfiguration.setShiftData(entityHolder.getShiftData());

		if (checkRollupRunConfigurationExists(rollupRunConfiguration)) {
			logger.info("Inserting new Rollup Config for entity ID: " + rollupRunConfiguration.getEntityId());
			logger.info("Inserting Rollup Run Configuration with values : {}" + rollupRunConfiguration.toString());
			rollupRunConfigurationRepository.save(rollupRunConfiguration);
			createAndPostTSDBMetric(rollupRunConfiguration);
		} else {
			logger.info("Skipping to add rollup Run Config as it exists for entity ID : "
					+ rollupRunConfiguration.getEntityId());
		}
	}

	private boolean checkRollupRunConfigurationExists(RollupRunConfiguration rollupRunConfiguration) {
		return rollupRunConfigurationRepository
				.findByEntityIdAndLayoutIdAndRollupConfigStd_IdAndSourceLoadAndProcessOrderAndRollupIntervalKeyAndShiftData_IdAndStatus(
						rollupRunConfiguration.getEntityId(), rollupRunConfiguration.getLayoutId(),
						rollupRunConfiguration.getRollupConfigStd().getId(), rollupRunConfiguration.getSourceLoad(),
						rollupRunConfiguration.getProcessOrder(), rollupRunConfiguration.getRollupIntervalKey(),
						rollupRunConfiguration.getShiftData().getId(), Constants.ACTIVE_STATUS)
				.isEmpty();
	}

}
