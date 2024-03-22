package com.logicladder.tscrollup.pojo;

import java.time.LocalDateTime;

import com.logicladder.tscrollup.model.Layout;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class LayoutRollupRequest {
	private Layout layout;
	private LocalDateTime reqStartTime;
	private LocalDateTime reqEndTime;
}
