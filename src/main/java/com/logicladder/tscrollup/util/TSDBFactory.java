package com.logicladder.tscrollup.util;

public class TSDBFactory {

	public static String generateTSDBMetric(Long orgId, String paramLabel, String intervalKey, String shiftKey) {
		String rollupMetric = Constants.ROLLUP_HEADER + orgId + "." + paramLabel + ".v1.rollup." + intervalKey;
		if (shiftKey != null) {
			rollupMetric = rollupMetric.concat("." + shiftKey);
		}

		return rollupMetric;
	}

}
