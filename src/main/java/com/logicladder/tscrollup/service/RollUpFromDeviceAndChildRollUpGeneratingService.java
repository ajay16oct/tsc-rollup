package com.logicladder.tscrollup.service;

import java.time.LocalDateTime;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.logicladder.tscrollup.DTO.RollupRunHistoryDTO;
import com.logicladder.tscrollup.model.RollupRunConfiguration;

@Service
public class RollUpFromDeviceAndChildRollUpGeneratingService extends BaseRollUpGeneratingService {

	@Autowired
	RollUpFromChildRollUpGeneratingService rollupFromChildRollUpGeneratingService;

	@Autowired
	RollupFromDeviceRollUpGeneratingService rollupFromDeviceRollUpGeneratingService;

	@Override
	public RollupRunHistoryDTO getStartTimeAndEndTime(RollupRunConfiguration rollupRunConfig,
			LocalDateTime reqStartTime, LocalDateTime reqEndTime) {

		RollupRunHistoryDTO rollUpRunHistoryChildRollUp = rollupFromChildRollUpGeneratingService
				.getStartTimeAndEndTime(rollupRunConfig, reqStartTime, reqEndTime);
		RollupRunHistoryDTO rollUpRunHistoryDeviceRollup = rollupFromDeviceRollUpGeneratingService
				.getStartTimeAndEndTime(rollupRunConfig, reqStartTime, reqEndTime);

		RollupRunHistoryDTO rollUpRunHistoryDeviceAndChildRollUp = new RollupRunHistoryDTO();

		if (rollUpRunHistoryChildRollUp == null && rollUpRunHistoryDeviceRollup == null) {
			return null;
		}

		if (rollUpRunHistoryDeviceRollup.getStartTime().isBefore(rollUpRunHistoryChildRollUp.getStartTime())) {
			rollUpRunHistoryDeviceAndChildRollUp.setStartTime(rollUpRunHistoryDeviceRollup.getStartTime());
		} else {
			rollUpRunHistoryDeviceAndChildRollUp.setStartTime(rollUpRunHistoryChildRollUp.getStartTime());
		}
		if (rollUpRunHistoryDeviceRollup.getEndTime().isBefore(rollUpRunHistoryChildRollUp.getEndTime())) {
			rollUpRunHistoryDeviceAndChildRollUp.setEndTime(rollUpRunHistoryChildRollUp.getEndTime());
		} else {
			rollUpRunHistoryDeviceAndChildRollUp.setEndTime(rollUpRunHistoryDeviceRollup.getEndTime());
		}
		rollUpRunHistoryDeviceAndChildRollUp
				.setRollupDeviceRunHistory(rollUpRunHistoryDeviceRollup.getRollupDeviceRunHistory());
		rollUpRunHistoryDeviceAndChildRollUp.setRollupRunAt(LocalDateTime.now());
		rollUpRunHistoryDeviceAndChildRollUp.setRollupRunConfiguration(rollupRunConfig);

//		if (rollUpRunHistoryChildRollUp.getGeneratedFrom().isBefore(rollUpRunHistoryDeviceRollup.getGeneratedFrom())) {
//			rollUpRunHistoryDeviceAndChildRollUp.setGeneratedFrom(rollUpRunHistoryChildRollUp.getGeneratedFrom());
//		} else {
//			rollUpRunHistoryDeviceAndChildRollUp.setGeneratedFrom(rollUpRunHistoryDeviceRollup.getGeneratedFrom());
//		}
//
//		if (rollUpRunHistoryChildRollUp.getGeneratedUpto().isBefore(rollUpRunHistoryDeviceRollup.getGeneratedUpto())) {
//			rollUpRunHistoryDeviceAndChildRollUp.setGeneratedUpto(rollUpRunHistoryChildRollUp.getGeneratedUpto());
//		} else {
//			rollUpRunHistoryDeviceAndChildRollUp.setGeneratedUpto(rollUpRunHistoryDeviceRollup.getGeneratedUpto());
//		}

		return rollUpRunHistoryDeviceAndChildRollUp;
	}

}
