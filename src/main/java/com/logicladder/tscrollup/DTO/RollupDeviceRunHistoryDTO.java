package com.logicladder.tscrollup.DTO;

import java.time.LocalDateTime;

import com.logicladder.tscrollup.model.Device;
import com.logicladder.tscrollup.model.RollupRunHistory;

import lombok.Data;

@Data
public class RollupDeviceRunHistoryDTO {

	private Long id;

	private Long rollupDeviceRunHistoryId;

	private RollupRunHistory rollupRunHistoryId;

	private Device device;

	private LocalDateTime GeneratedFrom;

	private LocalDateTime GeneratedUpto;

	private LocalDateTime RollupRunAt;

	private LocalDateTime parameterLastDataAt;

	private String status;

}
