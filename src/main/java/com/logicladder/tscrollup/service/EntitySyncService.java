package com.logicladder.tscrollup.service;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;

import com.logicladder.tscrollup.DTO.EntityRollupHolderDTO;
import com.logicladder.tscrollup.model.DeviceParameterInfo;
import com.logicladder.tscrollup.model.Entities;
import com.logicladder.tscrollup.model.EntityDeviceMapping;
import com.logicladder.tscrollup.model.EntityDeviceMappingProperties;
import com.logicladder.tscrollup.model.Layout;
import com.logicladder.tscrollup.model.RollupConfigurationIntervalMapStd;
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
@Component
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

	@Scheduled(cron = "${cron_value_entity_sync}")
	public void syncLayoutRollupRunConfiguration() {
		List<RollupConfigurationStd> rollupConfigStdList = rollupConfigStdRepo.findAllByStatus(Constants.ACTIVE_STATUS);
		logger.debug("Active rollup configurations:{}", rollupConfigStdList.size());

		List<Layout> layoutList = layoutRepo.findAllByStatus(Constants.ACTIVE_STATUS);
		// List<Layout> layoutList = layoutRepo.findByIdAndStatus(new Long(46l),
		// Constants.ACTIVE_STATUS);

		logger.debug("Number of Active Layouts:{}", layoutList.size());
		if (layoutList != null) {
			for (Layout layout : layoutList) {
				List<Entities> entities = layout.getEntities();
				logger.info("layoutId:{}, total entities:{}", layout.getId(), entities.size());

				for (RollupConfigurationStd rollupConfigStd : rollupConfigStdList) {
					logger.info("rollupConfigStdId:{}", rollupConfigStd.getId());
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
			} else {
				leafMap.remove(entity.getParent().getId());
			}
		}
		logger.debug("leafMap size:{}", leafMap.size());

		Map<Long, EntityRollupHolderDTO> entityHolderMap = new HashMap<>();
		for (Entities leafEntity : leafMap.values()) {
			preProcessLayoutEntities(leafEntity, 1, false, false, false, null, rollupConfigStd, entityHolderMap);
		}

		List<EntityRollupHolderDTO> entityHolderList = entityHolderMap.values().stream().collect(Collectors.toList());

		if (!entityHolderList.isEmpty()) {
			logger.info("entityHolderList size:{}", entityHolderList.size());

			Collections.sort(entityHolderList);

			Set<RollupConfigurationIntervalMapStd> rollupIntervalList = rollupConfigStd.getRollupConfigInterval();
			for (RollupConfigurationIntervalMapStd rollupInterval : rollupIntervalList) {
				for (EntityRollupHolderDTO entityHolder : entityHolderList) {
					generateRollupRunConfiguration(entityHolder, rollupConfigStd, rollupInterval);
				}
			}
		}
	}

	private void generateRollupRunConfiguration(EntityRollupHolderDTO entityHolder,
			RollupConfigurationStd rollupConfigStd, RollupConfigurationIntervalMapStd rollupInterval) {

		String rollupSource = getRollupSource(rollupConfigStd, entityHolder, rollupInterval);
		Boolean isParameterExistsOnDevice = rollupParameterExistsInEntity(entityHolder.getEntity().getId(),
				rollupConfigStd.getParamStd().getId());
		Map<String, Boolean> map = getSourceOrLoad(entityHolder.getEntity());

		Set<Entities> childrenEntities = entityHolder.getEntity().getChildren();

		Boolean isSourcePresentInAnyChildEntity = false;
		if (isParameterExistsOnDevice) {
			isSourcePresentInAnyChildEntity = checkSourcePresentInChildrenEntities(childrenEntities, rollupConfigStd);
		}
		if (rollupInterval.getIntervalKey().equalsIgnoreCase(Constants.HOUR_INTERVAL)
				&& ((entityHolder.isRollupRequired() && entityHolder.isRollupFromDevice()
						&& entityHolder.getOrder() > 1) && isSourcePresentInAnyChildEntity)
				&& isParameterExistsOnDevice && map.containsKey(Constants.SOURCE)) {
			rollupSource = Constants.ROLLUP_SRC_DEVICE_AND_CHILD_ROLLUP;

			logger.info("Rollup Source : {} ", rollupSource);
		}

		if (rollupInterval.getIntervalKey().equalsIgnoreCase(Constants.SHIFT_INTERVAL)) {
			processShiftDataList(entityHolder, rollupConfigStd, rollupInterval, rollupSource);
		} else {
			createRollupConfig(entityHolder, rollupConfigStd, rollupInterval, rollupSource, null);
		}

	}

	private Boolean checkSourcePresentInChildrenEntities(Set<Entities> childrenEntities,
			RollupConfigurationStd rollupConfigStd) {

		for (Entities entity : childrenEntities) {
			if (rollupParameterExistsInEntity(entity.getId(), rollupConfigStd.getParamStd().getId())) {
				List<EntityDeviceMapping> entityDeviceMappings = entityDeviceMappingRepository
						.findByEntities_IdAndStatus(entity.getId(), Constants.ACTIVE_STATUS);
				for (EntityDeviceMapping mapping : entityDeviceMappings) {
					List<EntityDeviceMappingProperties> properties = mapping.getProperties();
					for (EntityDeviceMappingProperties property : properties) {
						if (property.getKey().equalsIgnoreCase(Constants.SOURCE_OR_LOAD)
								&& property.getValue().equalsIgnoreCase(Constants.SOURCE))
							return true;

					}

				}
			}
		}
		return false;
	}

	private void createRollupConfig(EntityRollupHolderDTO entityHolder, RollupConfigurationStd rollupConfigStd,
			RollupConfigurationIntervalMapStd rollupInterval, String rollupSource, ShiftData shift) {
		logger.info(
				"createRollupConfig entityId:{}, rollupConfigStdId:{}, rollupInterval:{}, rollupSource:{}, shiftKey:{}",
				entityHolder.getEntity().getId(), rollupConfigStd.getId(), rollupInterval, rollupSource,
				shift == null ? "" : shift.getShiftKey());

		if (entityHolder.isSource()) {
			logger.info("Creating for source");
			createRollupRunConfiguration(entityHolder, rollupConfigStd, rollupInterval, Constants.SOURCE, rollupSource,
					shift);
		}

		if (entityHolder.isLoad()) {
			logger.info("Creating for load");
			createRollupRunConfiguration(entityHolder, rollupConfigStd, rollupInterval, Constants.LOAD, rollupSource,
					shift);
		}

		if (!entityHolder.isSource() && !entityHolder.isLoad()) {
			logger.info("Creating for non source/load");
			createRollupRunConfiguration(entityHolder, rollupConfigStd, rollupInterval, null, rollupSource, shift);
		}
	}

	private void processShiftDataList(EntityRollupHolderDTO entityHolder, RollupConfigurationStd rollupConfigStd,
			RollupConfigurationIntervalMapStd rollupInterval, String rollupSource) {

		List<ShiftData> shiftList = shiftDataRepository.findByOrgID(entityHolder.getEntity().getOrgId());
		if (shiftList.isEmpty()) {
			logger.debug("No Shift available for orgId:{}", entityHolder.getEntity().getOrgId());
			return;
		}
		for (ShiftData shift : shiftList) {
			createRollupConfig(entityHolder, rollupConfigStd, rollupInterval, rollupSource, shift);
		}
	}

	private String getRollupSource(RollupConfigurationStd rollupConfigStd, EntityRollupHolderDTO entityHolder,
			RollupConfigurationIntervalMapStd rollupInterval) {

		String rollupSrc = null;
		Boolean isParameterExistsOnDevice = rollupParameterExistsInEntity(entityHolder.getEntity().getId(),
				rollupConfigStd.getParamStd().getId());

//		Map<String, Boolean> map = getSourceOrLoad(entityHolder.getEntity());
//		if (isParameterExistsOnDevice && entityHolder.isRollupRequired() && (map.containsKey(Constants.SOURCE))
//				&& entityHolder.getOrder() > 1) {
//			// it means that the entity is not a leaf entity and it has source attached to
//			// it . So for that we need to make the
//			// roll up source as DEVICE_AND_CHILD_ROLLUP;
//
//			return Constants.ROLLUP_SRC_DEVICE_AND_CHILD_ROLLUP;
//		}
		if (rollupInterval.getIntervalKey().equalsIgnoreCase(Constants.DAY_INTERVAL)
				|| rollupInterval.getIntervalKey().equalsIgnoreCase(Constants.MONTH_INTERVAL)
				|| rollupInterval.getIntervalKey().equalsIgnoreCase(Constants.YEAR_INTERVAL)) {
			rollupSrc = Constants.ROLLUP_SRC_ROLLUP;
		} else {
			rollupSrc = entityHolder.isRollupFromDevice() ? Constants.ROLLUP_SRC_DEVICE
					: Constants.ROLLUP_SRC_CHILDROLLUP;
		}
		return rollupSrc;

	}

	private void preProcessLayoutEntities(Entities entity, int order, boolean isRollupRequired, boolean isSource,
			boolean isLoad, ShiftData shiftData, RollupConfigurationStd rollupConfigStd,
			Map<Long, EntityRollupHolderDTO> entityHolderMap) {
		logger.debug(
				"preProcessLayoutEntities rollupConfigStd:{}, entityId:{}, order:{}, isRollupRequired:{}, isSource:{}, isLoad:{}",
				rollupConfigStd.getId(), entity.getId(), order, isRollupRequired, isSource, isLoad);

		boolean isRollupFromDevice = rollupParameterExistsInEntity(entity.getId(),
				rollupConfigStd.getParamStd().getId());
		logger.debug("entityId:{}, paramStdId:{}, rollupParameterExists:{}", entity.getId(),
				rollupConfigStd.getParamStd().getId(), isRollupFromDevice);

		if (isRollupFromDevice || isRollupRequired) {

			if (!isRollupRequired) {
				isRollupRequired = true;
			}

			if (isRollupFromDevice) {

				Map<String, Boolean> sourceLoadMap = getSourceOrLoad(entity);

				if (sourceLoadMap.containsKey(Constants.SOURCE)) {
					logger.debug("source device exists on entityId:{}", entity.getId());
					isSource = sourceLoadMap.get(Constants.SOURCE);
				}

				if (sourceLoadMap.containsKey(Constants.LOAD)) {
					logger.debug("load device exists on entityId:{}", entity.getId());
					isLoad = sourceLoadMap.get(Constants.LOAD);
				}

			}

			EntityRollupHolderDTO entityRollupHolder = entityHolderMap.get(entity.getId());
			if (entityRollupHolder == null) {

				entityRollupHolder = new EntityRollupHolderDTO(entity, isRollupRequired, order, isRollupFromDevice,
						isSource, isLoad);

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
					logger.debug("Updating isLoad available for entity ID : " + entityRollupHolder.getEntity().getId());
				}

				if (!entityRollupHolder.isSource()) {
					entityRollupHolder.setSource(isSource);
					logger.debug(
							"Updating issource available for entity ID : " + entityRollupHolder.getEntity().getId());
				}

			}
		}
		Entities parentEntity = entity.getParent();
		if (parentEntity != null) {
			preProcessLayoutEntities(parentEntity, ++order, isRollupRequired, isSource, isLoad, shiftData,
					rollupConfigStd, entityHolderMap);
		}

	}

	private Map<String, Boolean> getSourceOrLoad(Entities entity) {
		Map<String, Boolean> sourceLoadMap = new HashMap<>();
		boolean foundSource = false;
		boolean foundLoad = false;

		List<EntityDeviceMapping> entityDeviceMappingList = entityDeviceMappingRepository
				.findByEntities_IdAndStatus(entity.getId(), Constants.ACTIVE_STATUS);

		if (entityDeviceMappingList != null) {
			for (EntityDeviceMapping entityDeviceMapping : entityDeviceMappingList) {
				List<EntityDeviceMappingProperties> deviceMappedProperties = entityDeviceMapping.getProperties();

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

	private boolean rollupParameterExistsInEntity(Long entityId, Long rollupParamStdId) {
		List<EntityDeviceMapping> attachedDeviceList = entityDeviceMappingRepository
				.findByEntities_IdAndStatus(entityId, Constants.ACTIVE_STATUS);
		if (!attachedDeviceList.isEmpty()) {
			for (EntityDeviceMapping attachedDevice : attachedDeviceList) {
				Set<DeviceParameterInfo> deviceParams = attachedDevice.getDevice().getDeviceParameterList();

				if (deviceParams.stream()
						.anyMatch(deviceParam -> deviceParam.getParameterStd().getId().equals(rollupParamStdId))) {
					logger.info("Device exists for entityId:{}, rollupParamStdId:{} on deviceId:{}", entityId,
							rollupParamStdId, attachedDevice.getDevice().getId());

					return true;

				}
			}
		}
		return false;

	}

	private void createRollupRunConfiguration(EntityRollupHolderDTO entityHolder,
			RollupConfigurationStd rollupConfigStd, RollupConfigurationIntervalMapStd rollupInterval,
			String sourceOrLoad, String rollupSource, ShiftData shift) {

		RollupRunConfiguration rollupRunConfiguration = new RollupRunConfiguration();

		rollupRunConfiguration.setOrgId(entityHolder.getEntity().getOrgId());
		rollupRunConfiguration.setEntityId(entityHolder.getEntity().getId());
		rollupRunConfiguration.setLayoutId(entityHolder.getEntity().getLayoutId());
		rollupRunConfiguration.setRollupConfigStd(rollupConfigStd);
		rollupRunConfiguration.setParameterStd(rollupConfigStd.getParamStd());
		rollupRunConfiguration.setRollupIntervalKey(rollupInterval.getRollupSourceIntervalKey());
		rollupRunConfiguration.setIntervalKey(rollupInterval.getIntervalKey());
		rollupRunConfiguration.setIntervalOrder(rollupInterval.getIntervalOrder());
		rollupRunConfiguration.setTimezone(entityHolder.getEntity().getRootOrg().getTimeZone());
		rollupRunConfiguration.setParentEntityId(
				(entityHolder.getEntity().getParent() != null) ? entityHolder.getEntity().getParent().getId() : null);
		rollupRunConfiguration.setProcessOrder(entityHolder.getOrder());
		rollupRunConfiguration.setRollupSrc(rollupSource);
		rollupRunConfiguration.setSourceLoad(sourceOrLoad);
		rollupRunConfiguration.setStatus(Constants.ACTIVE_STATUS);
		rollupRunConfiguration.setShiftData(shift);

		if (checkRollupRunConfigurationDoesNotExist(rollupRunConfiguration)) {
			logger.info("Inserting new Rollup Config for entity ID: " + rollupRunConfiguration.getEntityId());
			rollupRunConfigurationRepository.save(rollupRunConfiguration);

//			Creating TSDB Metric for first Time
			tsdbFactory.createAndPostTSDBMetric(rollupRunConfiguration.getOrgId(),
					rollupRunConfiguration.getParameterStd().getParamKey(), rollupRunConfiguration.getIntervalKey());
		} else {
			logger.info("Skipping to add rollup Run Config as it exists for entity ID : "
					+ rollupRunConfiguration.getEntityId());
		}
	}

	// @TODO create unique key
	private boolean checkRollupRunConfigurationDoesNotExist(RollupRunConfiguration rollupRunConfiguration) {
		return rollupRunConfigurationRepository
				.findByEntityIdAndLayoutIdAndRollupConfigStd_IdAndSourceLoadAndProcessOrderAndIntervalKeyAndShiftDataAndStatus(
						rollupRunConfiguration.getEntityId(), rollupRunConfiguration.getLayoutId(),
						rollupRunConfiguration.getRollupConfigStd().getId(), rollupRunConfiguration.getSourceLoad(),
						rollupRunConfiguration.getProcessOrder(), rollupRunConfiguration.getIntervalKey(),
						(rollupRunConfiguration.getShiftData() != null) ? rollupRunConfiguration.getShiftData() : null,
						Constants.ACTIVE_STATUS)
				.isEmpty();
	}

}
