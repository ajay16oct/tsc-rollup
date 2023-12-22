package com.logicladder.tscrollup.model;

import java.util.Set;

import javax.persistence.CascadeType;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.OneToMany;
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
@Table(name = "rollup_run_configuration")

public class RollupRunConfiguration {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "org_id")
	private Long orgId;

	@Column(name = "entity_id")
	private Long entityId;

	@Column(name = "layout_id")
	private int layoutId;

	@OneToOne
	@JoinColumn(name = "rollup_configuration_std_id", referencedColumnName = "id")
	private RollupConfigurationStd rollupConfigStd;

	@OneToOne
	@JoinColumn(name = "parameter_std_id", referencedColumnName = "id")
	private ParameterStd parameterStd;

	@Column(name = "source_or_load")
	private String sourceLoad;

	@Column(name = "rollup_Source")
	private String rollupSrc;

	@Column(name = "rollup_interval_key")
	private String rollupIntervalKey;

	@Column(name = "process_order")
	private int order;
	
	@OneToMany (mappedBy = "rollup_run_configuration", cascade = CascadeType.ALL)
	private Set<RollupEntityDeviceMapping> rollupEntityDeviceMap;

	@OneToOne
	@JoinColumn(name = "shift_data_id", referencedColumnName = "id")
	private ShiftData shiftData;

	@Column(name = "status")
	private String status;

}
