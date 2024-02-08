package com.logicladder.tscrollup.model;

import java.time.LocalDateTime;

import javax.persistence.CascadeType;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.FetchType;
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
@Table(name = "rollup_run_history")

public class RollupRunHistory {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne
	@JoinColumn(name = "rollup_run_config_id")
	private RollupRunConfiguration rollupRunConfig;

	@Column(name = "rollup_run_at")
	private LocalDateTime runAt;

	@Column(name = "generated_upto")
	private LocalDateTime GeneratedUpto;

	@Column(name = "generated_from")
	private LocalDateTime GeneratedFrom;

	@Column(name = "status")
	private String status;

	@OneToOne(mappedBy = "rollupRunHistory", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
	private RollupDeviceRunHistory rollupDeviceRunHistories;

}
