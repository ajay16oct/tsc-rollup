package com.logicladder.tscrollup.service;

import org.springframework.stereotype.Component;

import com.logicladder.tscrollup.util.Constants;

@Component
public class RollupGeneratingServiceFactory {

	private final RollupFromDeviceRollUpGeneratingService rollUpFromDeviceRollUpGeneratingService;

	private final RollUpFromChildRollUpGeneratingService rollupFromChildRollUpGeneratingService;

	private final RollUpFromRollUpGeneratingService rollUpFromRollUpGeneratingService;

	private final RollUpFromDeviceAndChildRollUpGeneratingService rollUpFromDeviceAndChildRollUpGeneratingService;

	public RollupGeneratingServiceFactory(
			RollupFromDeviceRollUpGeneratingService rollUpFromDeviceRollUpGeneratingService,
			RollUpFromChildRollUpGeneratingService rollupFromChildRollUpGeneratingService,
			RollUpFromRollUpGeneratingService rollUpFromRollUpGeneratingService,
			RollUpFromDeviceAndChildRollUpGeneratingService rollUpFromDeviceAndChildRollUpGeneratingService) {
		super();
		this.rollUpFromDeviceRollUpGeneratingService = rollUpFromDeviceRollUpGeneratingService;
		this.rollupFromChildRollUpGeneratingService = rollupFromChildRollUpGeneratingService;
		this.rollUpFromRollUpGeneratingService = rollUpFromRollUpGeneratingService;
		this.rollUpFromDeviceAndChildRollUpGeneratingService = rollUpFromDeviceAndChildRollUpGeneratingService;
	}

	public BaseRollUpGeneratingService getRollUpGeneratingService(String rollupType) {

		if (rollupType.equalsIgnoreCase(Constants.ROLLUP_SRC_DEVICE)) {
			return rollUpFromDeviceRollUpGeneratingService;
		} else if (rollupType.equalsIgnoreCase(Constants.ROLLUP_SRC_CHILDROLLUP)) {
			return rollupFromChildRollUpGeneratingService;
		} else if (rollupType.equalsIgnoreCase(Constants.ROLLUP_SRC_ROLLUP)) {
			return rollUpFromRollUpGeneratingService;
		} else if (rollupType.equalsIgnoreCase(Constants.ROLLUP_SRC_DEVICE_AND_CHILD_ROLLUP)) {
			return rollUpFromDeviceAndChildRollUpGeneratingService;
		} else {
			return null;
		}

	}
}
