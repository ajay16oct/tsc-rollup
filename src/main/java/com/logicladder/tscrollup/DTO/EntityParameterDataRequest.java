package com.logicladder.tscrollup.DTO;

import java.util.List;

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

public class EntityParameterDataRequest {

	@JsonProperty("interval")
	@NotBlank(message = "Interval cannot be Blank")
	private String interval;

	@JsonProperty("layoutId")
	private Long layoutId;

	@JsonProperty("entityID")
	private List<Long> entityIds;

	@JsonProperty("shiftKey")
	private String shiftKey;

	@JsonProperty("params")
	@NotEmpty(message = "Parameter List cannot be empty")
	private List<RequestParameter> params;

	@JsonProperty("showImmediateChildOnly")
	private Boolean showImmediateChildOnly;

	@JsonProperty("rollUpDataSource")
	private String rollUpDataSource;

	@JsonProperty("rollup_interval")
	private String rollupInterval;

	@JsonProperty("groupAll")
	private Boolean groupAll;

	@JsonProperty("startTime")
	private String startTime;

	@JsonProperty("endTime")
	private String endTime;

}
