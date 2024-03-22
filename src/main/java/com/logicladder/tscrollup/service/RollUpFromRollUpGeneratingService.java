package com.logicladder.tscrollup.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.logicladder.tscrollup.DAO.RollupRunConfigurationDAO;
import com.logicladder.tscrollup.DAO.RollupRunHistoryDAO;
import com.logicladder.tscrollup.DTO.RollupRunHistoryDTO;
import com.logicladder.tscrollup.model.RollupRunConfiguration;

@Service
public class RollUpFromRollUpGeneratingService extends BaseRollUpGeneratingService {

	@Autowired
	RollupRunConfigurationDAO rollupRunConfigDAO;
	@Autowired
	RollupRunHistoryDAO rollupRunHistoryDAO;

	@Override
	public RollupRunHistoryDTO getStartTimeAndEndTime(RollupRunConfiguration rollupRunConfig,
			LocalDateTime reqStartTime, LocalDateTime reqEndTime) {
		List<RollupRunConfiguration> rollupConfigList = rollupRunConfigDAO.findMatchingRollupConfig(rollupRunConfig);
		logger.debug("matching rollupConfigList size:{}", rollupConfigList.size());

		return getStartAndEndTimeFromRollupRunHistory(rollupRunConfig, rollupConfigList);

	}

}
