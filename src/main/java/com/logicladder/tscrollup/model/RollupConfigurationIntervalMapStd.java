package com.logicladder.tscrollup.model;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.FetchType;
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
@Table(name = "rollup_configuration_interval_map_std")

public class RollupConfigurationIntervalMapStd {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@OneToOne(fetch = FetchType.EAGER)
	@JoinColumn(name = "rollup_configuration_std_id", referencedColumnName = "id")
	private RollupConfigurationStd rollupConfigStd;

	@Column(name = "interval_key")
	private String intervalKey;

	@Column(name = "rollup_interval_key")
	private String rollupSourceIntervalKey;

	@Column(name = "interval_order")
	private Integer intervalOrder;

	@Column(name = "status")
	private String status;

}
