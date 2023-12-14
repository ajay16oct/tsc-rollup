package com.logicladder.tscrollup.requestDTO;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotEmpty;

import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@ToString

public class RollupEntityDataRequestDTO {

	@JsonProperty("rollup_interval")
	@NotBlank(message = "Interval cannot be Blank")
	private String interval;

	@JsonProperty("layoutId")
	private int layoutId;

	@JsonProperty("entityId")
	private Long entityId;

	@JsonProperty("shiftKey")
	private Long shiftKey;

	@JsonProperty("param")
	@NotEmpty(message = "Parameter List cannot be empty")
	private RollupEntityParameterDataRequestDTO params;

	@JsonProperty("showImmediateChildOnly")
	private Boolean showImmediateChildOnly;

	@JsonProperty("rollUpDataSource")
	private String rollUpDataSource;

	@JsonProperty("groupAll")
	private Boolean groupAll;

	@JsonProperty("startTime")
	private String startTime;

	@JsonProperty("endTime")
	private String endTime;

}
