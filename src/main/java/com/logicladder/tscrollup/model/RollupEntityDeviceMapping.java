package com.logicladder.tscrollup.model;

import java.time.LocalDateTime;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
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
@Table(name = "rollup_entity_device_mapping")

public class RollupEntityDeviceMapping {

	@Id
	@GeneratedValue(strategy = GenerationType.AUTO)
	private int id;

	@JoinColumn(name = "rollup_run_configuration_id")
	private int rollupConfig;
	
	@Column(name = "device_id")
	private Long deviceId;
	
	@Column(name = "device_Last_Data_At")
	private LocalDateTime deviceParamLastDataAt;

	@Column(name = "status")
	private String status;
}
