package com.logicladder.tscrollup.requestDTO;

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

public class RollupEntityDataRequestDTO {

	@JsonProperty("interval")
	@NotBlank(message = "Interval cannot be Blank")
	private String interval;

	@JsonProperty("layoutId")
	private Long layoutId;

	@JsonProperty("entityID")
	private Integer entityId;

	@JsonProperty("shiftKey")
	private Long shiftKey;

	@JsonProperty("param")
	@NotEmpty(message = "Parameter List cannot be empty")
	private List<RollupEntityParameterDataRequestDTO> params;

	@JsonProperty("loadOrSource")
	private String loadOrSource;

	@JsonProperty("showImmediateChildOnly")
	private Boolean showImmediateChildOnly;

	@JsonProperty("rollupSourceData")
	private String rollupSourceData;

	@JsonProperty("groupAll")
	private Boolean groupAll;

	@JsonProperty("startTime")
	private String startTime;

	@JsonProperty("endTime")
	private String endTime;

}
