package com.logicladder.tscrollup.model;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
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
@Table(name = "rollup_configuration_std")

public class RollupConfigurationStd {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@OneToOne
	@JoinColumn(name = "parmeter_std_id", referencedColumnName = "id")
	private ParameterStd paramStd;

	@Column(name = "interval_key")
	private String intervalKey;

	@Column(name = "rollup_interval_key")
	private String rollupIntervalKey;

	@Column(name = "interval_order")
	private Integer intervalOrder;

	@Column(name = "status")
	private String status;

	@Column(name = "aggregation")
	private String aggr;

}
