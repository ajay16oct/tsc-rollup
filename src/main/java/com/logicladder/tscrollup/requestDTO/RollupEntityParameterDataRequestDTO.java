package com.logicladder.tscrollup.requestDTO;

import javax.validation.constraints.NotBlank;

import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@ToString

public class RollupEntityParameterDataRequestDTO {
	
	@JsonProperty("name")
	@NotBlank(message = "Parameter name cannot be null")
	private String parameterName;

	@JsonProperty("dsAgg")
	@NotBlank(message = "Down sample aggregation cannot be null")
	private String dsAgg;

	@JsonProperty("agg")
	@NotBlank(message = "Aggregation cannot be null")
	private String aggregateMethod;

	@JsonProperty("source_or_load")
	private String sourceOrLoad;

	@JsonProperty("sourceLoadType")
	private String sourceLoadType;

}
