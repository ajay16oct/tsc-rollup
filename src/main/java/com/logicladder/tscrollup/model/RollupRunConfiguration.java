package com.logicladder.tscrollup.model;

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
@Table(name = "rollup_run_configuration")

public class RollupRunConfiguration {

	@Id
	@GeneratedValue(strategy = GenerationType.AUTO)
	private int id;

	@Column(name = "org_id")
	private int orgId;

	@Column(name = "entity_id")
	private Long entityId;

	@Column(name = "layout_id")
	private int layoutId;

	@Column(name = "rollup_configuration_std_id")
	private int rollupConfigStdId;

	@Column(name = "parameter_std_id")
	private Long parameterStdId;

	@Column(name = "source_or_load")
	private String sourceOrLoad;

	@Column(name = "rollup_Source")
	private String rollupSrc;

	@Column(name = "rollup_interval_key")
	private String rollupIntervalKey;

	@Column(name = "order")
	private int order;

	@Column(name = "status")
	private String status;

}
