package com.logicladder.tscrollup.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.logicladder.tscrollup.DTO.RollupRunHistoryDTO;
import com.logicladder.tscrollup.model.RollupRunConfiguration;
import com.logicladder.tscrollup.repository.RollupRunConfigurationRepository;

@Service
public class RollUpFromChildRollUpGeneratingService extends BaseRollUpGeneratingService {

	@Autowired
	RollupRunConfigurationRepository rollupRunConfigRepo;

	@Override
	public RollupRunHistoryDTO getStartTimeAndEndTime(RollupRunConfiguration rollupRunConfig,
			LocalDateTime reqStartTime, LocalDateTime reqEndTime) {

		List<RollupRunConfiguration> childRollupConfigList = rollupRunConfigRepo
				.findByParentEntityIdAndIntervalKeyAndParameterStd_Id(rollupRunConfig.getEntityId(),
						rollupRunConfig.getIntervalKey(), rollupRunConfig.getParameterStd().getId());

		return getStartAndEndTimeFromRollupRunHistory(rollupRunConfig, childRollupConfigList);

	}

}
