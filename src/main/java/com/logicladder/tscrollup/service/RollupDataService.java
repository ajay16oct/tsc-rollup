package com.logicladder.tscrollup.service;

import java.time.LocalDateTime;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;

import com.logicladder.tscrollup.model.Layout;
import com.logicladder.tscrollup.pojo.LayoutRollupRequest;
import com.logicladder.tscrollup.repository.LayoutRepository;
import com.logicladder.tscrollup.util.Constants;

@Service
@Component
public class RollupDataService {

	Logger logger = LoggerFactory.getLogger(RollupDataService.class);

	@Autowired
	LayoutRepository layoutRepo;

	@Autowired
	LayoutRollupRunnerService layoutRollupRunner;

	//@Scheduled(cron = "${cron_value_rollup_service}")
	public void generateRollup() {
		generateRollup(null, null, null);
	}

	public void generateRollup(Long layoutID, LocalDateTime reqStartTime, LocalDateTime reqEndTime) {
		logger.info("Starting rollup data Service");

		List<Layout> layoutList = null;
		if (layoutID == null) {
			layoutList = layoutRepo.findAllByStatus(Constants.ACTIVE_STATUS);
		} else {
			layoutList = layoutRepo.findByIdAndStatus(layoutID, Constants.ACTIVE_STATUS);
		}

		logger.info("Active layouts found []: " + layoutList.size());

		for (Layout layout : layoutList) {
			LayoutRollupRequest req = new LayoutRollupRequest(layout, reqStartTime, reqEndTime);
			layoutRollupRunner.generateRollupForLayout(req);
		}
	}
}
