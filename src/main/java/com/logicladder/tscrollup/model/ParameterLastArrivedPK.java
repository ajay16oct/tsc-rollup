package com.logicladder.tscrollup.model;

import java.io.Serializable;

import javax.persistence.Column;
import javax.persistence.Embeddable;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Embeddable
public class ParameterLastArrivedPK implements Serializable {

	private static final long serialVersionUID = -1909639254464371140L;

	@Column(name = "parameter_std_id")
	private Long parameterStdId;

	@Column(name = "device_id")
	private Long deviceId;

}
