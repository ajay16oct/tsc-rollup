package com.logicladder.tscrollup.model;

import java.time.LocalDateTime;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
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
	@GeneratedValue(strategy = GenerationType.AUTO)
	private int id;
	
	@ManyToOne
	@JoinColumn(name = "rollup_run_config_id", referencedColumnName = "id" )
	private RollupRunConfiguration rollupRunConfig;
	
	@Column(name = "last_Rollup_Run_At")
	private LocalDateTime lastRunAt;
	
	@Column(name = "last_Generated_Upto")
	private LocalDateTime lastGeneratedUpto;
	
	@Column(name = "last_Generated_From")
	private LocalDateTime lastGeneratedFrom;
	
	@Column(name = "status")
	private String status;

}
