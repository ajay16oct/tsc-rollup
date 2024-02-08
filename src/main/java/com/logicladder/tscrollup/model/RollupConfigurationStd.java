package com.logicladder.tscrollup.model;

import java.util.Set;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.FetchType;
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
@Table(name = "rollup_configuration_std")

public class RollupConfigurationStd {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@OneToOne
	@JoinColumn(name = "parameter_std_id", referencedColumnName = "id")
	private ParameterStd paramStd;

	@Column(name = "aggregation")
	private String aggr;

	@Column(name = "status")
	private String status;

	@OneToMany(mappedBy = "rollupConfigStd" , fetch = FetchType.EAGER)
	private Set<RollupConfigurationIntervalMapStd> rollupConfigInterval;

}
