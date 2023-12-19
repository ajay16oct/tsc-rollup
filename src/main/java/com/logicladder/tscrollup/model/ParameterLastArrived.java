package com.logicladder.tscrollup.model;

import java.time.LocalDateTime;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "parameter_last_arrived")
public class ParameterLastArrived {

	@Id
	@GeneratedValue(strategy = GenerationType.AUTO)
	private Long id;

	@Column(name = "device_id")
	private Long deviceId;

	@Column(name = "device_param_info_id")
	private Long deviceParamInfoId;

	@Column(name = "last_arrived_at")
	private LocalDateTime lastArrivedAt;

	@Column(name = "status")
	private String status;

	@Column(name = "creation_date")
	private LocalDateTime creationDate;

	@Column(name = "created_by")
	private Long createdBy;

	@Column(name = "last_updated_by")
	private Long lastUpdatedBy;
}
