package com.logicladder.tscrollup.DTO;

import java.time.LocalDateTime;
import java.util.List;

import com.logicladder.tscrollup.model.RollupRunConfiguration;

import lombok.Data;

@Data
public class RollupRunHistoryDTO {

	private LocalDateTime startTime;
	
	private LocalDateTime endTime;
	
	private RollupRunConfiguration rollupRunConfiguration;
	
	private LocalDateTime GeneratedFrom;

	private LocalDateTime GeneratedUpto;
	
	private LocalDateTime RollupRunAt;
	
	private List<RollupDeviceRunHistoryDTO> rollupDeviceRunHistory;



}
