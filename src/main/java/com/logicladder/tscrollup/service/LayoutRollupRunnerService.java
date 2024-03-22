package com.logicladder.tscrollup.service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.logicladder.tscrollup.DAO.RollupRunConfigurationDAO;
import com.logicladder.tscrollup.DAO.RollupRunHistoryDAO;
import com.logicladder.tscrollup.DTO.EntityParameterDataRequest;
import com.logicladder.tscrollup.DTO.RequestParameter;
import com.logicladder.tscrollup.DTO.RollupDataResponseDTO;
import com.logicladder.tscrollup.DTO.RollupDeviceRunHistoryDTO;
import com.logicladder.tscrollup.DTO.RollupRunHistoryDTO;
import com.logicladder.tscrollup.model.Layout;
import com.logicladder.tscrollup.model.RollupDeviceRunHistory;
import com.logicladder.tscrollup.model.RollupRunConfiguration;
import com.logicladder.tscrollup.model.RollupRunHistory;
import com.logicladder.tscrollup.pojo.LayoutRollupRequest;
import com.logicladder.tscrollup.repository.EntityDeviceMappingRepository;
import com.logicladder.tscrollup.repository.LayoutRepository;
import com.logicladder.tscrollup.repository.ParameterLastArrivedRepo;
import com.logicladder.tscrollup.repository.RollupDeviceRunHistoryRepository;
import com.logicladder.tscrollup.repository.RollupRunConfigurationRepository;
import com.logicladder.tscrollup.repository.RollupRunHistoryRepository;
import com.logicladder.tscrollup.util.Constants;

@Service
public class LayoutRollupRunnerService {
	Logger logger = LoggerFactory.getLogger(RollupDataService.class);

	private final WebClient webClient;

	@Value("${com.ll.dataURI}")
	private String dataURI;

	public LayoutRollupRunnerService(WebClient webClient) {
		this.webClient = webClient;
	}

	@Autowired
	TSDBFactory tsdbFactory;

	@Autowired
	RollupRunConfigurationRepository rollupRunConfigRepo;

	@Autowired
	RollupRunHistoryRepository rollupRunHistoryRepo;

	@Autowired
	RollupDeviceRunHistoryRepository rollupDeviceRunHistoryRepo;

	@Autowired
	EntityDeviceMappingRepository entityDeviceMapRepo;

	@Autowired
	IsoDateTimeHandler dateTimeHandler;

	@Autowired
	ParameterLastArrivedRepo parameterLastArrivedRepo;

	@Autowired
	LayoutRepository layoutRepo;

	@Autowired
	RollupRunConfigurationDAO rollupRunConfigDAO;

	@Autowired
	RollupRunHistoryDAO rollupRunHistoryDAO;

	@Autowired
	RollupGeneratingServiceFactory rollUpGeneratingServiceFactory;

	BaseRollUpGeneratingService baseRollUpGeneratingService;

	@Async
	public void generateRollupForLayout(LayoutRollupRequest req) {
		Layout layout = req.getLayout();
		logger.info("Running rollup for layoutId:{}", layout.getId());
		try {
			List<RollupRunConfiguration> rollupRunConfigurationList = rollupRunConfigRepo
					.findByLayoutIdAndStatus(layout.getId(), Constants.ACTIVE_STATUS);
			logger.info("No of Rollup Configurations:{}, layoutId:{}", rollupRunConfigurationList.size(),
					layout.getId());

			if (!rollupRunConfigurationList.isEmpty()) {
				Comparator<RollupRunConfiguration> comparator = Comparator
						.comparingInt(RollupRunConfiguration::getIntervalOrder)
						.thenComparingInt(RollupRunConfiguration::getProcessOrder);
				Collections.sort(rollupRunConfigurationList, comparator);
				for (RollupRunConfiguration rollupRunConfig : rollupRunConfigurationList) {
					if (rollupRunConfig.getIntervalKey().toUpperCase().equals(Constants.SHIFT_INTERVAL)) {
						continue;
					}
					baseRollUpGeneratingService = rollUpGeneratingServiceFactory
							.getRollUpGeneratingService(rollupRunConfig.getRollupSrc());
					RollupRunHistoryDTO rollupRunHistoryDTO = baseRollUpGeneratingService
							.getStartTimeAndEndTime(rollupRunConfig, req.getReqStartTime(), req.getReqEndTime());
					if (rollupRunHistoryDTO == null) {
						logger.info("Skipping rollupRunConfigId:{}", rollupRunConfig.getId());
					} else {
						logger.info("rollupRunConfigId:{}, startTime:{}, endTime:{}", rollupRunConfig.getId(),
								rollupRunHistoryDTO.getStartTime(), rollupRunHistoryDTO.getEndTime());

						List<EntityParameterDataRequest> rollupEntityRequestList = prepareEntityRequestsForRollup(
								rollupRunConfig, rollupRunHistoryDTO.getStartTime(), rollupRunHistoryDTO.getEndTime());

						boolean status = getEntityDataAndPostToTSDB(rollupEntityRequestList, rollupRunConfig,
								layout.getOrgId());

						if (status) {
							handleSuccessfulTSDBPersist(rollupRunConfig, rollupRunHistoryDTO);

						} else {
							logger.error("Failed rollup for layoutId:{}, entityId:{}", rollupRunConfig.getLayoutId(),
									rollupRunConfig.getEntityId());
							logger.info("Stop further processing for layoutId:{}", rollupRunConfig.getLayoutId());
							return;
						}
					}

				}

//				processRollupRunConfig(rollupRunConfigurationList, req.getReqStartTime(), req.getReqEndTime(),
//						layout.getOrgId());
			}
		} catch (Exception e) {
			logger.error("Failed rollup for layoutId:{}", layout.getId());
			throw e;
		} finally {
			logger.info("Done rollup for layoutId:{}", layout.getId());
		}
	}

//	private void processRollupRunConfig(List<RollupRunConfiguration> rollupRunConfigList, LocalDateTime reqStartTime,
//			LocalDateTime reqEndTime, Long orgId) {
//
//		int counter = 0;
//		for (RollupRunConfiguration rollupRunConfig : rollupRunConfigList) {
//			if (rollupRunConfig.getIntervalKey().toUpperCase().equals(Constants.SHIFT_INTERVAL)) {
//				continue;
//			}
//			logger.info(
//					"Running rollup for counter:{}, layoutId:{},  entityId:{}, rollupRunConfigId:{}, "
//							+ "intervalOrder:{}, processOrder:{}",
//					++counter, rollupRunConfig.getLayoutId(), rollupRunConfig.getEntityId(), rollupRunConfig.getId(),
//					rollupRunConfig.getIntervalOrder(), rollupRunConfig.getProcessOrder());
//
//			RollupRunHistoryDTO rollupRunHistoryDTO = getStartAndEndTime(rollupRunConfig, reqStartTime, reqEndTime);
//
//			if (rollupRunHistoryDTO == null) {
//				logger.info("Skipping rollupRunConfigId:{}", rollupRunConfig.getId());
//			} else {
//				logger.info("rollupRunConfigId:{}, startTime:{}, endTime:{}", rollupRunConfig.getId(),
//						rollupRunHistoryDTO.getStartTime(), rollupRunHistoryDTO.getEndTime());
//
//				List<EntityParameterDataRequest> rollupEntityRequestList = prepareEntityRequestsForRollup(
//						rollupRunConfig, rollupRunHistoryDTO.getStartTime(), rollupRunHistoryDTO.getEndTime());
//
//				boolean status = getEntityDataAndPostToTSDB(rollupEntityRequestList, rollupRunConfig, orgId);
//
//				if (status) {
//					handleSuccessfulTSDBPersist(rollupRunConfig, rollupRunHistoryDTO);
//
//				} else {
//					logger.error("Failed rollup for layoutId:{}, entityId:{}", rollupRunConfig.getLayoutId(),
//							rollupRunConfig.getEntityId());
//					logger.info("Stop further processing for layoutId:{}", rollupRunConfig.getLayoutId());
//					return;
//				}
//			}
//		}
//	}
//
	private boolean getEntityDataAndPostToTSDB(List<EntityParameterDataRequest> rollupEntityRequestList,
			RollupRunConfiguration rollupRunConfig, Long orgId) {
		for (EntityParameterDataRequest rollupEntityRequest : rollupEntityRequestList) {
			List<RollupDataResponseDTO> dataResponseList = getEntityDataForRollup(rollupRunConfig, rollupEntityRequest,
					orgId);

			if (dataResponseList == null) {
				return false;
			}

			if (!dataResponseList.isEmpty()) {
				for (RollupDataResponseDTO dataResponse : dataResponseList) {
					if (dataResponse.getStatus().equalsIgnoreCase(Constants.NODATA)) {
						logger.info("No data for rollupRunConfigId:{}, entityId:{}, startTime:{}, endTime:{}",
								rollupRunConfig.getId(), rollupRunConfig.getEntityId(),
								rollupEntityRequest.getStartTime(), rollupEntityRequest.getEndTime());
					} else {
						JSONArray preparedDataForTSDB = prepareDataForPostingToTSDB(dataResponse, rollupRunConfig);

						boolean persistToTSDB = tsdbFactory.persistDataToTSDB(preparedDataForTSDB);

						if (persistToTSDB) {
							logger.info(
									"Success - Data post for rollupRunConfigId:{}, entityId:{}, startTime:{}, endTime:{}",
									rollupRunConfig.getId(), rollupRunConfig.getEntityId(),
									rollupEntityRequest.getStartTime(), rollupEntityRequest.getEndTime());
						} else {
							logger.error(
									"Failed - Data post for rollupRunConfigId:{}, entityId:{}, startTime:{}, endTime:{}",
									rollupRunConfig.getId(), rollupRunConfig.getEntityId(),
									rollupEntityRequest.getStartTime(), rollupEntityRequest.getEndTime());
							return false;
						}
					}
				}
			}
		}

		return true;
	}

//
	private void handleSuccessfulTSDBPersist(RollupRunConfiguration rollupRunConfig,
			RollupRunHistoryDTO rollupRunHistoryDTO) {
		logger.info("Rollup Data persisted on TSDB for entityId {}", rollupRunConfig.getEntityId());
		saveRollupRunHistory(rollupRunConfig, rollupRunHistoryDTO.getStartTime(), rollupRunHistoryDTO.getEndTime());

		if (rollupRunConfig.getRollupSrc().equalsIgnoreCase(Constants.ROLLUP_SRC_DEVICE)) {
			saveRollupDeviceRunHistory(rollupRunHistoryDTO);
		}
	}

//
	private void saveRollupDeviceRunHistory(RollupRunHistoryDTO rollupRunHistoryDTO) {
		List<RollupDeviceRunHistoryDTO> rollupDeviceRunHistoryDTOList = rollupRunHistoryDTO.getRollupDeviceRunHistory();

		if (!rollupDeviceRunHistoryDTOList.isEmpty()) {
			List<RollupDeviceRunHistory> rollupDeviceRunHistoryList = rollupDeviceRunHistoryDTOList.stream()
					.map(dto -> {
						RollupDeviceRunHistory rollupDeviceRunHistory = new RollupDeviceRunHistory();

						if (dto.getRollupDeviceRunHistoryId() != null) {
							rollupDeviceRunHistory.setId(dto.getRollupDeviceRunHistoryId());
						} else {
							rollupDeviceRunHistory.setStatus(Constants.ACTIVE_STATUS);
						}
						rollupDeviceRunHistory.setDevice(dto.getDevice());
						rollupDeviceRunHistory
								.setRollupRunConfiguration(rollupRunHistoryDTO.getRollupRunConfiguration());
						rollupDeviceRunHistory.setLastGeneratedFrom(dto.getGeneratedFrom());
						rollupDeviceRunHistory.setLastGeneratedUpto(dto.getGeneratedUpto());
						rollupDeviceRunHistory.setLastDataAt(dto.getParameterLastDataAt());

						return rollupDeviceRunHistory;
					}).collect(Collectors.toList());

			rollupDeviceRunHistoryRepo.saveAll(rollupDeviceRunHistoryList);
			logger.info("Updating Rollup Device Run History for rollup Config ID : "
					+ rollupRunHistoryDTO.getRollupRunConfiguration().getId());
		}
	}
//
//	private LocalDateTime getParameterLastArrived(Device device, ParameterStd parameterStd) {
//
//		for (DeviceParameterInfo deviceParameterInfo : device.getDeviceParameterList()) {
//			if (deviceParameterInfo.getParameterStd().getId().equals(parameterStd.getId())) {
//
//				ParameterLastArrived parameterLastArrived = parameterLastArrivedRepo
//						.findById(deviceParameterInfo.getId()).orElse(null);
//				if (parameterLastArrived != null) {
//					return parameterLastArrived.getLastArrivedAt();
//				}
//			}
//		}
//		return null;
//	}
//
//	private RollupRunHistoryDTO getStartAndEndTime(RollupRunConfiguration rollupRunConfig, LocalDateTime reqStartTime,
//			LocalDateTime reqEndTime) {
//		logger.debug("rollupSrc;{}", rollupRunConfig.getRollupSrc());
//		if (rollupRunConfig.getRollupSrc().equalsIgnoreCase(Constants.ROLLUP_SRC_DEVICE)) {
//			return getStartAndEndTimeForDeviceSource(rollupRunConfig, reqStartTime, reqEndTime);
//		} else if (rollupRunConfig.getRollupSrc().equalsIgnoreCase(Constants.ROLLUP_SRC_ROLLUP)) {
//			return getStartAndTimeForRollupSource(rollupRunConfig);
//		} else if (rollupRunConfig.getRollupSrc().equalsIgnoreCase(Constants.ROLLUP_SRC_CHILDROLLUP)) {
//			return getStartAndEndTimeForChildRollupSource(rollupRunConfig);
//		} else {
//			logger.warn("Invalid rollupSrc:{} for rollupRunConfigId:{}", rollupRunConfig.getRollupSrc(),
//					rollupRunConfig.getId());
//			return null;
//		}
//	}

//	private RollupRunHistoryDTO getStartAndEndTimeForChildRollupSource(RollupRunConfiguration rollupRunConfig) {
//		List<RollupRunConfiguration> childRollupConfigList = rollupRunConfigRepo
//				.findByParentEntityIdAndIntervalKeyAndParameterStd_Id(rollupRunConfig.getEntityId(),
//						rollupRunConfig.getIntervalKey(), rollupRunConfig.getParameterStd().getId());
//
//		return getStartAndEndTimeFromRollupRunHistory(rollupRunConfig, childRollupConfigList);
//	}
//
//	private RollupRunHistoryDTO getStartAndTimeForRollupSource(RollupRunConfiguration rollupRunConfig) {
//		List<RollupRunConfiguration> rollupConfigList = rollupRunConfigDAO.findMatchingRollupConfig(rollupRunConfig);
//		logger.debug("matching rollupConfigList size:{}", rollupConfigList.size());
//
//		return getStartAndEndTimeFromRollupRunHistory(rollupRunConfig, rollupConfigList);
//	}
//
//	private RollupRunHistoryDTO getStartAndEndTimeFromRollupRunHistory(RollupRunConfiguration rollupRunConfig,
//			List<RollupRunConfiguration> rollupConfigList) {
//		List<RollupRunHistory> runHistoryList = new ArrayList<RollupRunHistory>();
//
//		List<RollupRunHistory> rollupRunHistoryList = rollupRunHistoryDAO.getRollupRunHistory(rollupRunConfig.getId(),
//				true, null);
//
//		if (rollupRunHistoryList.isEmpty()) {
//
//			for (RollupRunConfiguration runConfig : rollupConfigList) {
//				runHistoryList.addAll(rollupRunHistoryDAO.getRollupRunHistory(runConfig.getId(), false, null));
//			}
//
//		} else {
//			// rollupRunHistoryList will have only 1 record
//			String lastRunAt = String.valueOf(rollupRunHistoryList.get(0).getRunAt());
//			for (RollupRunConfiguration matchingConfig : rollupConfigList) {
//				runHistoryList
//						.addAll(rollupRunHistoryDAO.getRollupRunHistory(matchingConfig.getId(), false, lastRunAt));
//			}
//		}
//
//		if (!runHistoryList.isEmpty()) {
//			LocalDateTime startTime = Collections
//					.min(runHistoryList, Comparator.comparing(RollupRunHistory::getGeneratedFrom)).getGeneratedFrom();
//			LocalDateTime endTime = Collections
//					.max(runHistoryList, Comparator.comparing(RollupRunHistory::getGeneratedUpto)).getGeneratedUpto();
//
//			RollupRunHistoryDTO rollupRunHistoryDTO = new RollupRunHistoryDTO();
//			rollupRunHistoryDTO.setRollupRunAt(LocalDateTime.now());
//			rollupRunHistoryDTO.setStartTime(truncateTime(startTime, rollupRunConfig));
//			rollupRunHistoryDTO.setEndTime(endTime);
//			rollupRunHistoryDTO.setRollupRunConfiguration(rollupRunConfig);
//
//			return rollupRunHistoryDTO;
//		} else {
//			return null;
//		}
//	}
//
//	private RollupRunHistoryDTO getStartAndEndTimeForDeviceSource(RollupRunConfiguration rollupRunConfig,
//			LocalDateTime reqStartTime, LocalDateTime reqEndTime) {
//		List<RollupDeviceRunHistoryDTO> rollupDeviceRunHistoryDTOList = generateDeviceRunHistoryDTOList(rollupRunConfig,
//				reqStartTime, reqEndTime);
//		logger.debug("rollupDeviceRunHistoryDTOList size:{}", rollupDeviceRunHistoryDTOList.size());
//
//		if (!rollupDeviceRunHistoryDTOList.isEmpty()) {
//			LocalDateTime startTime = Collections.min(rollupDeviceRunHistoryDTOList,
//					Comparator.comparing(RollupDeviceRunHistoryDTO::getGeneratedFrom)).getGeneratedFrom();
//			LocalDateTime endTime = Collections.max(rollupDeviceRunHistoryDTOList,
//					Comparator.comparing(RollupDeviceRunHistoryDTO::getGeneratedUpto)).getGeneratedUpto();
//			logger.debug("rollupRunConfigId:{}, startTime:{}, endTime:{}", rollupRunConfig.getId(), startTime, endTime);
//			RollupRunHistoryDTO rollupRunHistoryDTO = getRollupRunHistoryDTOProperties(rollupRunConfig,
//					rollupDeviceRunHistoryDTOList, startTime, endTime);
//
//			return rollupRunHistoryDTO;
//		} else {
//			return null;
//		}
//	}
//
	// TODO handle add/removal of devices
//	private List<RollupDeviceRunHistoryDTO> generateDeviceRunHistoryDTOList(RollupRunConfiguration rollupRunConfig,
//			LocalDateTime reqStartTime, LocalDateTime reqEndTime) {
//		List<RollupDeviceRunHistoryDTO> rollupDeviceRunHistoryDTOList = new ArrayList<>();
//
//		Set<RollupDeviceRunHistory> deviceRunHistoryList = rollupRunConfig.getRollupDeviceRunHistory();
//		Map<Long, RollupDeviceRunHistory> deviceRunHistoryMap = new HashMap<Long, RollupDeviceRunHistory>();
//		for (RollupDeviceRunHistory rollupDeviceRunHistory : deviceRunHistoryList) {
//			deviceRunHistoryMap.put(rollupDeviceRunHistory.getDevice().getId(), rollupDeviceRunHistory);
//		}
//		logger.debug("deviceRunHistoryMap size:{}", deviceRunHistoryMap.size());
//
//		List<EntityDeviceMapping> entityDeviceMappingList = entityDeviceMapRepo
//				.findByEntities_Id(rollupRunConfig.getEntityId());
//		logger.debug("entityDeviceMappingList size:{}", entityDeviceMappingList.size());
//
//		for (EntityDeviceMapping entityDeviceMapping : entityDeviceMappingList) {
//			Set<DeviceParameterInfo> deviceParameterList = entityDeviceMapping.getDevice().getDeviceParameterList();
//			for (DeviceParameterInfo deviceParameter : deviceParameterList) {
//				if (isMatchingDeviceParameter(deviceParameter, rollupRunConfig)) {
//					logger.debug(
//							"matching parameter found for rollupRunConfigId:{}, deviceId:{}"
//									+ "deviceParameterId:{}, parameterStdId:{}",
//							rollupRunConfig.getId(), entityDeviceMapping.getDevice().getId(), deviceParameter.getId(),
//							rollupRunConfig.getParameterStd().getId());
//					LocalDateTime lastDataAt = getParameterLastArrived(entityDeviceMapping.getDevice(),
//							deviceParameter.getParameterStd());
//
//					logger.debug("deviceId:{},  deviceParameterId:{}, lastDataAt:{} ",
//							entityDeviceMapping.getDevice().getId(), deviceParameter.getId(), lastDataAt);
//					if (lastDataAt != null) {
//						LocalDateTime startTime = deviceParameter.getCreationDate();
//						if (reqStartTime != null && reqEndTime != null) {
//							if (startTime.isBefore(reqStartTime)) {
//								logger.debug(
//										"Overriding startTime as it is before reqStartTime, startTime:{}, reqStartTime:{}",
//										startTime, reqStartTime);
//								startTime = reqStartTime;
//							}
//
//							if (lastDataAt.isAfter(reqEndTime)) {
//								logger.debug(
//										"Overriding lastDataAt as it is after reqEndTime, lastDataAt:{}, reqEndTime:{}",
//										lastDataAt, reqEndTime);
//								lastDataAt = reqEndTime;
//							}
//						}
//
//						RollupDeviceRunHistory deviceRunHistory = deviceRunHistoryMap
//								.get(entityDeviceMapping.getDevice().getId());
//						if (deviceRunHistory == null) {
//							if (reqStartTime == null || reqEndTime == null
//									|| reqEndTime.isAfter(deviceParameter.getCreationDate())) {
//								logger.debug(
//										"Creating rollupDeviceRunHistoryDTO reqEndTime:{}, "
//												+ "deviceParameter creationDate:{}",
//										reqEndTime, deviceParameter.getCreationDate());
//								RollupDeviceRunHistoryDTO rollupDeviceRunHistoryDTO = createRollupDeviceRunHistoryDTO(
//										entityDeviceMapping, deviceParameter, startTime, lastDataAt);
//								rollupDeviceRunHistoryDTOList.add(rollupDeviceRunHistoryDTO);
//							} else {
//								logger.debug(
//										"Not creating rollupDeviceRunHistoryDTO as reqEndTime:{} is after "
//												+ "deviceParameter creationDate:{}",
//										reqEndTime, deviceParameter.getCreationDate());
//							}
//						} else {
//							if (lastDataAt.isAfter(deviceRunHistory.getLastDataAt())) {
//								logger.debug("Run rollup as lastDataAt:{} is after deviceRunHistory.getLastDataAt:{}",
//										lastDataAt, deviceRunHistory.getLastDataAt());
//								RollupDeviceRunHistoryDTO rollupDeviceRunHistoryDTO = updateRollupDeviceRunHistoryDTO(
//										deviceRunHistory, deviceParameter, lastDataAt);
//								rollupDeviceRunHistoryDTOList.add(rollupDeviceRunHistoryDTO);
//							} else {
//								logger.debug(
//										"Skipping rollup as lastDataAt:{} is not after deviceRunHistory.getLastDataAt:{}",
//										lastDataAt, deviceRunHistory.getLastDataAt());
//							}
//						}
//					}
//				}
//			}
//		}
//
//		return rollupDeviceRunHistoryDTOList;
//	}
//
//	private boolean isMatchingDeviceParameter(DeviceParameterInfo deviceParameter,
//			RollupRunConfiguration rollupRunConfig) {
//		return ((deviceParameter.getParameterStd().getId().equals(rollupRunConfig.getParameterStd().getId()))
//				&& !deviceParameter.getIsDeleted());
//
//	}
//
//	private RollupDeviceRunHistoryDTO updateRollupDeviceRunHistoryDTO(RollupDeviceRunHistory deviceRunHistory,
//			DeviceParameterInfo deviceParameter, LocalDateTime lastDataAt) {
//		RollupDeviceRunHistoryDTO rollupDeviceRunHistoryDTO = new RollupDeviceRunHistoryDTO();
//		rollupDeviceRunHistoryDTO.setId(deviceRunHistory.getId());
//		rollupDeviceRunHistoryDTO.setDevice(deviceRunHistory.getDevice());
//		rollupDeviceRunHistoryDTO.setParameterLastDataAt(lastDataAt);
//		rollupDeviceRunHistoryDTO.setGeneratedFrom(deviceRunHistory.getLastGeneratedUpto());
//		rollupDeviceRunHistoryDTO.setGeneratedUpto(lastDataAt);
//		rollupDeviceRunHistoryDTO.setRollupRunAt(LocalDateTime.now());
//		return rollupDeviceRunHistoryDTO;
//	}
//
//	private RollupDeviceRunHistoryDTO createRollupDeviceRunHistoryDTO(EntityDeviceMapping entityDeviceMapping,
//			DeviceParameterInfo deviceParameter, LocalDateTime startTime, LocalDateTime lastDataAt) {
//		RollupDeviceRunHistoryDTO rollupDeviceRunHistoryDTO = new RollupDeviceRunHistoryDTO();
//		rollupDeviceRunHistoryDTO.setDevice(entityDeviceMapping.getDevice());
//		rollupDeviceRunHistoryDTO.setParameterLastDataAt(lastDataAt);
//		rollupDeviceRunHistoryDTO.setGeneratedFrom(startTime);
//		rollupDeviceRunHistoryDTO.setGeneratedUpto(lastDataAt);
//		rollupDeviceRunHistoryDTO.setRollupRunAt(LocalDateTime.now());
//		return rollupDeviceRunHistoryDTO;
//	}
//
//	private RollupRunHistoryDTO getRollupRunHistoryDTOProperties(RollupRunConfiguration rollupRunConfig,
//			List<RollupDeviceRunHistoryDTO> rollupDeviceRunHistoryDTOList, LocalDateTime startTime,
//			LocalDateTime endTime) {
//		RollupRunHistoryDTO rollupRunHistoryDTO = new RollupRunHistoryDTO();
//		rollupRunHistoryDTO.setRollupRunAt(LocalDateTime.now());
//		rollupRunHistoryDTO.setStartTime(truncateTime(startTime, rollupRunConfig));
//		rollupRunHistoryDTO.setEndTime(endTime);
//		rollupRunHistoryDTO.setRollupRunConfiguration(rollupRunConfig);
//		rollupRunHistoryDTO.setRollupDeviceRunHistory(rollupDeviceRunHistoryDTOList);
//		return rollupRunHistoryDTO;
//	}
//
//	private LocalDateTime truncateTime(LocalDateTime time, RollupRunConfiguration rollupConfig) {
//		switch (rollupConfig.getIntervalKey().toUpperCase()) {
//		case Constants.HOUR_INTERVAL:
//			return time.withMinute(0).withSecond(0);
//
//		case Constants.DAY_INTERVAL:
//			return time.withHour(0).withMinute(0).withSecond(0);
//
//		case Constants.MONTH_INTERVAL:
//			return time.withDayOfMonth(1).withHour(0).withMinute(0).withSecond(0);
//
//		case Constants.YEAR_INTERVAL:
//			return time.withDayOfYear(1).withHour(0).withMinute(0).withSecond(0);
//
//		case Constants.SHIFT_INTERVAL:
//			LocalTime sTime = rollupConfig.getShiftData().getStartOn();
//			time = time.with(sTime);
//			return time;
//
//		default:
//			throw new IllegalArgumentException("Invalid rollup interval: " + rollupConfig.getIntervalKey());
//		}
//	}
//
	private void saveRollupRunHistory(RollupRunConfiguration rollupRunConfig, LocalDateTime startTime,
			LocalDateTime endTime) {
		RollupRunHistory rollupRunHistory = new RollupRunHistory();

		rollupRunHistory.setRollupRunConfig(rollupRunConfig);
		rollupRunHistory.setGeneratedFrom(startTime);
		rollupRunHistory.setGeneratedUpto(endTime);
		rollupRunHistory.setRunAt(LocalDateTime.now());

		rollupRunHistoryRepo.save(rollupRunHistory);
		logger.info("Rollup Data persisted on TSDB for entityId {}", rollupRunConfig.getEntityId());
	}

//
//	private EntityParameterDataRequest prepareEntityRequestForRollup(RollupRunConfiguration rollupRunConfig,
//			LocalDateTime startTime, LocalDateTime endTime) {
//
//		EntityParameterDataRequest rollupEntityRequest = new EntityParameterDataRequest();
//		List<RequestParameter> rollupParamRequestList = new ArrayList<>();
//
//// 		To Handle List of Entities as expected by Data Service
//		List<Long> entityIds = Collections.singletonList(rollupRunConfig.getEntityId());
//
//		RequestParameter rollupParamRequest = new RequestParameter();
//		rollupParamRequest.setAggregateMethod(rollupRunConfig.getRollupConfigStd().getAggr());
//		rollupParamRequest.setDsAgg(rollupRunConfig.getRollupConfigStd().getAggr());
//		rollupParamRequest.setSourceOrLoad(
//				rollupRunConfig.getSourceLoad() != null ? rollupRunConfig.getSourceLoad().toLowerCase() : null);
//		rollupParamRequest.setParameterName(rollupRunConfig.getParameterStd().getParamMetric());
//		rollupParamRequest.setSourceLoadType(Constants.ENTITY_GROUPING);
//		rollupParamRequestList.add(rollupParamRequest);
//
//		rollupEntityRequest.setParams(rollupParamRequestList);
//		rollupEntityRequest.setEntityIds(entityIds);
//		rollupEntityRequest.setGroupAll(true);
//		if (Constants.SHIFT_INTERVAL.equals(rollupRunConfig.getIntervalKey().toUpperCase())) {
//			rollupEntityRequest.setInterval("all");
//		} else {
//			rollupEntityRequest.setInterval(rollupRunConfig.getIntervalKey().concat("_1"));
//		}
//		rollupEntityRequest.setRollupInterval(rollupRunConfig.getRollupIntervalKey());
//		rollupEntityRequest.setLayoutId(rollupRunConfig.getLayoutId());
//		rollupEntityRequest.setRollUpDataSource(rollupRunConfig.getRollupSrc());
//		rollupEntityRequest.setShowImmediateChildOnly(
//				rollupRunConfig.getRollupSrc().equalsIgnoreCase(Constants.ROLLUP_SRC_CHILDROLLUP));
//		rollupEntityRequest.setStartTime(formatDateAndTime(startTime, rollupRunConfig.getTimezone().getRawOffset()));
//		rollupEntityRequest.setEndTime(formatDateAndTime(endTime, rollupRunConfig.getTimezone().getRawOffset()));
//
//		return rollupEntityRequest;
//	}
//
//	private String formatDateAndTime(LocalDateTime ldt, String offset) {
//
//		String ISOFormat = dateTimeHandler.convertToLocalDateTimeWithOffset(ldt, offset);
//
//		return ISOFormat;
//	}
//
	private List<RollupDataResponseDTO> getEntityDataForRollup(RollupRunConfiguration rollupRunConfig,
			EntityParameterDataRequest rollupDataRequestDTO, Long orgId) {
		logger.info("rollupDataRequestDTO for rollupRunConfigId:{}, entityId:{}, rollupDataRequestDTO:{}",
				rollupRunConfig.getId(), rollupDataRequestDTO.getEntityIds(), rollupDataRequestDTO.toString());

		try {
			String response = webClient.post().uri(dataURI, orgId).contentType(MediaType.APPLICATION_JSON)
					.bodyValue(rollupDataRequestDTO).retrieve().bodyToMono(String.class).block();

			if (response != null) {
				logger.info("Received response from data service: {}", response);
				return convertResponseToDTO(response);
			} else {
				logger.error("No response received from data service");
			}
		} catch (Exception e) {
			logger.error("Error in fetching entity values from data service for entity ID : "
					+ rollupDataRequestDTO.getEntityIds(), e);
		}

		return null;
	}

//
	private List<RollupDataResponseDTO> convertResponseToDTO(String response) throws JsonProcessingException {
		try {
			ObjectMapper objectMapper = new ObjectMapper();
			return objectMapper.readValue(response, new TypeReference<List<RollupDataResponseDTO>>() {
			});
		} catch (JsonProcessingException e) {
			logger.error("Error parsing JSON response", e);
			return null;
		}

	}

//
	private JSONArray prepareDataForPostingToTSDB(RollupDataResponseDTO dataResponse,
			RollupRunConfiguration rollupRunConfig) {
		logger.debug("Preparing Rollup data to post on TSDB : {}", dataResponse);
		JSONArray jsonArray = new JSONArray();

		List<Map<String, String>> dataPoints = dataResponse.getData();
		JSONObject tags = new JSONObject();

		String rollupMetric = generateTSDBMetric(rollupRunConfig);

		for (Map<String, String> dataPoint : dataPoints) {
			JSONObject jsonObject = new JSONObject();

			String timestamp = dataPoint.get("date");
			String value = dataPoint.get("value");

			jsonObject.put("stdParam", dataResponse.getParamName());
			jsonObject.put("timestamp", dateTimeHandler.convertToEpochMillis(timestamp));
			jsonObject.put("value", value);

			tags.put("entityId", String.valueOf(dataResponse.getEntityID()));
			tags.put("source_or_load", dataResponse.getSourceOrLoad());
			tags.put("sourceLoadType", dataResponse.getSourceLoadType().replace(" ", "_"));

			if (rollupRunConfig.getRollupIntervalKey().equalsIgnoreCase(Constants.SHIFT_INTERVAL)) {
				rollupMetric = rollupMetric.concat("." + rollupRunConfig.getRollupIntervalKey());
				tags.put("shift", rollupRunConfig.getRollupIntervalKey());
			}

			jsonObject.put("metric", rollupMetric);
			jsonObject.put("tags", tags);
			jsonArray.put(jsonObject);

		}
		logger.info("Prepared Rollup Data to be posted on TSDB: {}", jsonArray);
		return jsonArray;
	}

	private String generateTSDBMetric(RollupRunConfiguration rollupRunConfiguration) {
		String rollupMetric = TSDBFactory.generateTSDBMetric(rollupRunConfiguration.getOrgId(),
				rollupRunConfiguration.getParameterStd().getParamKey(), rollupRunConfiguration.getIntervalKey());
		return rollupMetric;
	}

//
	private List<EntityParameterDataRequest> prepareEntityRequestsForRollup(RollupRunConfiguration rollupRunConfig,
			LocalDateTime startTime, LocalDateTime endTime) {
		if (rollupRunConfig.getIntervalKey().toUpperCase().equals(Constants.SHIFT_INTERVAL)) {
			LocalTime sTime = rollupRunConfig.getShiftData().getStartOn();
			LocalTime eTime = rollupRunConfig.getShiftData().getEndOn();

			if (sTime != null && eTime != null) {
				startTime = startTime.with(sTime);
				endTime = endTime.with(eTime);
				if (endTime.isBefore(startTime)) {
					endTime = endTime.plusDays(1l);
				}
			} else {
				throw new IllegalArgumentException("Invalid start and end time for shift interval.");
			}
		}
//
//		List<EntityParameterDataRequest> rollupEntityRequestList = new ArrayList<>();
//		LocalDateTime currentStartTime = startTime;
//
//		while (currentStartTime.isBefore(endTime)) {
//			LocalDateTime currentEndTime = getIntervalEndTime(rollupRunConfig, currentStartTime);
//			if (currentEndTime.isAfter(endTime)) {
//				currentEndTime = endTime;
//			}
//
//			EntityParameterDataRequest rollupEntityRequest = prepareEntityRequestForRollup(rollupRunConfig,
//					currentStartTime, currentEndTime);
//			rollupEntityRequestList.add(rollupEntityRequest);
//
//			currentStartTime = getNextIntervalStartTime(rollupRunConfig, currentStartTime);
//		}
//
//		return rollupEntityRequestList;
//
//	}
//
//	private LocalDateTime getIntervalEndTime(RollupRunConfiguration rollupRunConfig, LocalDateTime startTime) {
//		LocalDateTime nextStartTime = null;
//		switch (rollupRunConfig.getIntervalKey().toUpperCase()) {
//		case Constants.HOUR_INTERVAL:
//			nextStartTime = startTime.plusDays(1);
//			break;
//
//		case Constants.DAY_INTERVAL:
//			nextStartTime = startTime.plusMonths(1);
//			break;
//
//		case Constants.MONTH_INTERVAL:
//			nextStartTime = startTime.plusYears(1);
//			break;
//
//		case Constants.YEAR_INTERVAL:
//			nextStartTime = startTime.plusYears(10);
//			break;
//
//		case Constants.SHIFT_INTERVAL:
//			LocalTime duration = rollupRunConfig.getShiftData().getDuration();
//			nextStartTime = startTime.plus(Duration.ofHours(duration.getHour()).plusMinutes(duration.getMinute()));
//			break;
//
//		default:
//			throw new IllegalArgumentException("Invalid interval key: " + rollupRunConfig.getIntervalKey());
//		}
//
//		return nextStartTime;
//	}
//
//	private LocalDateTime getNextIntervalStartTime(RollupRunConfiguration rollupRunConfig, LocalDateTime startTime) {
//		LocalDateTime nextStartTime = null;
//		switch (rollupRunConfig.getIntervalKey().toUpperCase()) {
//		case Constants.HOUR_INTERVAL:
//			nextStartTime = startTime.plusDays(1);
//			break;
//
//		case Constants.DAY_INTERVAL:
//			nextStartTime = startTime.plusMonths(1);
//			break;
//
//		case Constants.MONTH_INTERVAL:
//			nextStartTime = startTime.plusYears(1);
//			break;
//
//		case Constants.YEAR_INTERVAL:
//			nextStartTime = startTime.plusYears(10);
//			break;
//
//		case Constants.SHIFT_INTERVAL:
//			nextStartTime = startTime.plusDays(1);
//			break;
//
//		default:
//			throw new IllegalArgumentException("Invalid interval key: " + rollupRunConfig.getIntervalKey());
//		}
//
//		return nextStartTime;
//	}
}
