package com.logicladder.tscrollup.model;

import java.time.LocalDateTime;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.OneToOne;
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
@Table(name = "rollup_device_run_history")

public class RollupDeviceRunHistory {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne
	@JoinColumn(name = "rollup_run_configuration_id")
	private RollupRunConfiguration rollupRunConfiguration;

	@OneToOne
	@JoinColumn(name = "rollup_run_history_id")
	private RollupRunHistory rollupRunHistory;

	@OneToOne
	@JoinColumn(name = "device_id", referencedColumnName = "id")
	private Device device;

	@Column(name = "last_generated_from")
	private LocalDateTime lastGeneratedFrom;

	@Column(name = "last_generated_upto")
	private LocalDateTime lastGeneratedUpto;

	@Column(name = "last_data_at")
	private LocalDateTime lastDataAt;

	@Column(name = "status")
	private String status;
}
