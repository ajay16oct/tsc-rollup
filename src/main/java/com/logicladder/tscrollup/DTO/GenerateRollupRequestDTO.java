package com.logicladder.tscrollup.DTO;

import java.time.LocalDateTime;

import lombok.Data;

@Data
public class GenerateRollupRequestDTO {

	private LocalDateTime startTime;

	private LocalDateTime endTime;

}
