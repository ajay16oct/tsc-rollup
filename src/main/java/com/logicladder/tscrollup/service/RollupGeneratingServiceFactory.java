package com.logicladder.tscrollup.service;

import org.springframework.stereotype.Component;

import com.logicladder.tscrollup.util.Constants;

@Component
public class RollupGeneratingServiceFactory {

	private final RollupFromDeviceRollUpGeneratingService rollUpFromDeviceRollUpGeneratingService;

	private final RollUpFromChildRollUpGeneratingService rollupFromChildRollUpGeneratingService;

	private final RollUpFromRollUpGeneratingService rollUpFromRollUpGeneratingService;

	public RollupGeneratingServiceFactory(
			RollupFromDeviceRollUpGeneratingService rollUpFromDeviceRollUpGeneratingService,
			RollUpFromChildRollUpGeneratingService rollupFromChildRollUpGeneratingService,
			RollUpFromRollUpGeneratingService rollUpFromRollUpGeneratingService) {
		super();
		this.rollUpFromDeviceRollUpGeneratingService = rollUpFromDeviceRollUpGeneratingService;
		this.rollupFromChildRollUpGeneratingService = rollupFromChildRollUpGeneratingService;
		this.rollUpFromRollUpGeneratingService = rollUpFromRollUpGeneratingService;
	}

	public BaseRollUpGeneratingService getRollUpGeneratingService(String rollupType) {

		if (rollupType.equalsIgnoreCase(Constants.ROLLUP_SRC_DEVICE)) {
			return rollUpFromDeviceRollUpGeneratingService;
		} else if (rollupType.equalsIgnoreCase(Constants.ROLLUP_SRC_CHILDROLLUP)) {
			return rollupFromChildRollUpGeneratingService;
		} else if (rollupType.equalsIgnoreCase(Constants.ROLLUP_SRC_ROLLUP)) {
			return rollUpFromRollUpGeneratingService;
		} else {
			return null;
		}

	}
}
