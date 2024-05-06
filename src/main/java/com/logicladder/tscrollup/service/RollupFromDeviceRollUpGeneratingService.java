package com.logicladder.tscrollup.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.logicladder.tscrollup.DTO.RollupDeviceRunHistoryDTO;
import com.logicladder.tscrollup.DTO.RollupRunHistoryDTO;
import com.logicladder.tscrollup.model.Device;
import com.logicladder.tscrollup.model.DeviceParameterInfo;
import com.logicladder.tscrollup.model.EntityDeviceMapping;
import com.logicladder.tscrollup.model.ParameterLastArrived;
import com.logicladder.tscrollup.model.ParameterStd;
import com.logicladder.tscrollup.model.RollupDeviceRunHistory;
import com.logicladder.tscrollup.model.RollupRunConfiguration;
import com.logicladder.tscrollup.repository.EntityDeviceMappingRepository;
import com.logicladder.tscrollup.repository.ParameterLastArrivedRepo;
import com.logicladder.tscrollup.util.Constants;

@Service
public class RollupFromDeviceRollUpGeneratingService extends BaseRollUpGeneratingService {

	@Autowired
	EntityDeviceMappingRepository entityDeviceMapRepo;
	@Autowired
	ParameterLastArrivedRepo parameterLastArrivedRepo;

	Logger logger = LoggerFactory.getLogger(getClass());

	@Override
	public RollupRunHistoryDTO getStartTimeAndEndTime(RollupRunConfiguration rollupRunConfig,
			LocalDateTime reqStartTime, LocalDateTime reqEndTime) {
		List<RollupDeviceRunHistoryDTO> rollupDeviceRunHistoryDTOList = generateDeviceRunHistoryDTOList(rollupRunConfig,
				reqStartTime, reqEndTime);
		logger.debug("rollupDeviceRunHistoryDTOList size:{}", rollupDeviceRunHistoryDTOList.size());

		if (!rollupDeviceRunHistoryDTOList.isEmpty()) {
			LocalDateTime startTime = Collections.min(rollupDeviceRunHistoryDTOList,
					Comparator.comparing(RollupDeviceRunHistoryDTO::getGeneratedFrom)).getGeneratedFrom();
			LocalDateTime endTime = Collections.max(rollupDeviceRunHistoryDTOList,
					Comparator.comparing(RollupDeviceRunHistoryDTO::getGeneratedUpto)).getGeneratedUpto();
			logger.debug("rollupRunConfigId:{}, startTime:{}, endTime:{}", rollupRunConfig.getId(), startTime, endTime);
			RollupRunHistoryDTO rollupRunHistoryDTO = getRollupRunHistoryDTOProperties(rollupRunConfig,
					rollupDeviceRunHistoryDTOList, startTime, endTime);

			return rollupRunHistoryDTO;
		} else {
			return null;
		}

	}

	private List<RollupDeviceRunHistoryDTO> generateDeviceRunHistoryDTOList(RollupRunConfiguration rollupRunConfig,
			LocalDateTime reqStartTime, LocalDateTime reqEndTime) {
		List<RollupDeviceRunHistoryDTO> rollupDeviceRunHistoryDTOList = new ArrayList<>();

		Set<RollupDeviceRunHistory> deviceRunHistoryList = rollupRunConfig.getRollupDeviceRunHistory();
		Map<Long, RollupDeviceRunHistory> deviceRunHistoryMap = new HashMap<Long, RollupDeviceRunHistory>();
		for (RollupDeviceRunHistory rollupDeviceRunHistory : deviceRunHistoryList) {
			deviceRunHistoryMap.put(rollupDeviceRunHistory.getDevice().getId(), rollupDeviceRunHistory);
		}
		logger.debug("deviceRunHistoryMap size:{}", deviceRunHistoryMap.size());

		List<EntityDeviceMapping> entityDeviceMappingList = entityDeviceMapRepo
				.findByEntities_IdAndStatus(rollupRunConfig.getEntityId(), Constants.ACTIVE_STATUS);
		logger.debug("entityDeviceMappingList size:{}", entityDeviceMappingList.size());

		for (EntityDeviceMapping entityDeviceMapping : entityDeviceMappingList) {
			Set<DeviceParameterInfo> deviceParameterList = entityDeviceMapping.getDevice().getDeviceParameterList();
			for (DeviceParameterInfo deviceParameter : deviceParameterList) {
				if (isMatchingDeviceParameter(deviceParameter, rollupRunConfig)) {
					logger.debug(
							"matching parameter found for rollupRunConfigId:{}, deviceId:{}"
									+ "deviceParameterId:{}, parameterStdId:{}",
							rollupRunConfig.getId(), entityDeviceMapping.getDevice().getId(), deviceParameter.getId(),
							rollupRunConfig.getParameterStd().getId());
					LocalDateTime lastDataAt = getParameterLastArrived(entityDeviceMapping.getDevice(),
							deviceParameter.getParameterStd());

					logger.debug("deviceId:{},  deviceParameterId:{}, lastDataAt:{} ",
							entityDeviceMapping.getDevice().getId(), deviceParameter.getId(), lastDataAt);
					if (lastDataAt != null) {
						LocalDateTime deviceParameterCreationTime = deviceParameter.getCreationDate();
						if (reqStartTime != null && reqEndTime != null) {
							if (deviceParameterCreationTime.isBefore(reqStartTime)) {
								logger.debug(
										"Overriding startTime as it is before reqStartTime, startTime:{}, reqStartTime:{}",
										deviceParameterCreationTime, reqStartTime);
								deviceParameterCreationTime = reqStartTime;
							}

//							if (lastDataAt.isAfter(reqEndTime)) {
//								logger.debug(
//										"Overriding lastDataAt as it is after reqEndTime, lastDataAt:{}, reqEndTime:{}",
//										lastDataAt, reqEndTime);
//								lastDataAt = reqEndTime;
							// }
						}

						RollupDeviceRunHistory deviceRunHistory = deviceRunHistoryMap
								.get(entityDeviceMapping.getDevice().getId());
						if (deviceRunHistory == null) {
							if (reqStartTime == null || reqEndTime == null
									|| reqEndTime.isAfter(deviceParameter.getCreationDate())) {
								logger.debug(
										"Creating rollupDeviceRunHistoryDTO reqEndTime:{}, "
												+ "deviceParameter creationDate:{}",
										reqEndTime, deviceParameter.getCreationDate());
								RollupDeviceRunHistoryDTO rollupDeviceRunHistoryDTO = createRollupDeviceRunHistoryDTO(
										entityDeviceMapping, deviceParameter, deviceParameterCreationTime, lastDataAt,
										reqEndTime);
								rollupDeviceRunHistoryDTOList.add(rollupDeviceRunHistoryDTO);
							} else {
								logger.debug(
										"Not creating rollupDeviceRunHistoryDTO as reqEndTime:{} is after "
												+ "deviceParameter creationDate:{}",
										reqEndTime, deviceParameter.getCreationDate());
							}
						} else {
							if (lastDataAt.isAfter(deviceRunHistory.getLastDataAt())) {
								logger.debug("Run rollup as lastDataAt:{} is after deviceRunHistory.getLastDataAt:{}",
										lastDataAt, deviceRunHistory.getLastDataAt());
								RollupDeviceRunHistoryDTO rollupDeviceRunHistoryDTO = updateRollupDeviceRunHistoryDTO(
										deviceRunHistory, deviceParameter, lastDataAt, reqEndTime);
								rollupDeviceRunHistoryDTOList.add(rollupDeviceRunHistoryDTO);
							} else {
								logger.debug(
										"Skipping rollup as lastDataAt:{} is not after deviceRunHistory.getLastDataAt:{}",
										lastDataAt, deviceRunHistory.getLastDataAt());
							}
						}
					}
				}
			}
		}

		return rollupDeviceRunHistoryDTOList;
	}

	private RollupRunHistoryDTO getRollupRunHistoryDTOProperties(RollupRunConfiguration rollupRunConfig,
			List<RollupDeviceRunHistoryDTO> rollupDeviceRunHistoryDTOList, LocalDateTime startTime,
			LocalDateTime endTime) {
		RollupRunHistoryDTO rollupRunHistoryDTO = new RollupRunHistoryDTO();
		rollupRunHistoryDTO.setRollupRunAt(LocalDateTime.now());
		rollupRunHistoryDTO.setStartTime(truncateTime(startTime, rollupRunConfig));
		rollupRunHistoryDTO.setEndTime(endTime);
		rollupRunHistoryDTO.setRollupRunConfiguration(rollupRunConfig);
		rollupRunHistoryDTO.setRollupDeviceRunHistory(rollupDeviceRunHistoryDTOList);
		return rollupRunHistoryDTO;
	}

	private LocalDateTime getParameterLastArrived(Device device, ParameterStd parameterStd) {

		for (DeviceParameterInfo deviceParameterInfo : device.getDeviceParameterList()) {
			if (deviceParameterInfo.getParameterStd().getId().equals(parameterStd.getId())) {

				ParameterLastArrived parameterLastArrived = parameterLastArrivedRepo
						.findById(deviceParameterInfo.getId()).orElse(null);
				if (parameterLastArrived != null) {
					return parameterLastArrived.getLastArrivedAt();
				}
			}
		}
		return null;
	}

	private boolean isMatchingDeviceParameter(DeviceParameterInfo deviceParameter,
			RollupRunConfiguration rollupRunConfig) {
		return ((deviceParameter.getParameterStd().getId().equals(rollupRunConfig.getParameterStd().getId()))
				&& !deviceParameter.getIsDeleted());

	}

	private RollupDeviceRunHistoryDTO createRollupDeviceRunHistoryDTO(EntityDeviceMapping entityDeviceMapping,
			DeviceParameterInfo deviceParameter, LocalDateTime startTime, LocalDateTime lastDataAt,
			LocalDateTime reqEndTime) {
		RollupDeviceRunHistoryDTO rollupDeviceRunHistoryDTO = new RollupDeviceRunHistoryDTO();
		rollupDeviceRunHistoryDTO.setDevice(entityDeviceMapping.getDevice());
		rollupDeviceRunHistoryDTO.setParameterLastDataAt(lastDataAt);
		rollupDeviceRunHistoryDTO.setGeneratedFrom(startTime);
		if (reqEndTime != null) {
			rollupDeviceRunHistoryDTO.setGeneratedUpto(reqEndTime);
		} else {
			rollupDeviceRunHistoryDTO.setGeneratedUpto(lastDataAt);
		}
		rollupDeviceRunHistoryDTO.setRollupRunAt(LocalDateTime.now());
		return rollupDeviceRunHistoryDTO;
	}

	private RollupDeviceRunHistoryDTO updateRollupDeviceRunHistoryDTO(RollupDeviceRunHistory deviceRunHistory,
			DeviceParameterInfo deviceParameter, LocalDateTime lastDataAt, LocalDateTime reqEndTime) {
		RollupDeviceRunHistoryDTO rollupDeviceRunHistoryDTO = new RollupDeviceRunHistoryDTO();
		rollupDeviceRunHistoryDTO.setId(deviceRunHistory.getId());
		rollupDeviceRunHistoryDTO.setDevice(deviceRunHistory.getDevice());
		rollupDeviceRunHistoryDTO.setParameterLastDataAt(lastDataAt);
		rollupDeviceRunHistoryDTO.setGeneratedFrom(deviceRunHistory.getLastGeneratedUpto());
		if (reqEndTime != null)
			rollupDeviceRunHistoryDTO.setGeneratedUpto(reqEndTime);
		else {
			rollupDeviceRunHistoryDTO.setGeneratedUpto(lastDataAt);
		}
		rollupDeviceRunHistoryDTO.setRollupRunAt(LocalDateTime.now());
		return rollupDeviceRunHistoryDTO;
	}
}
