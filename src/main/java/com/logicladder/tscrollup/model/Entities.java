package com.logicladder.tscrollup.model;

import javax.persistence.Column;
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
@javax.persistence.Entity

@Table(name = "entities")
public class Entities {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id")
	private Long id;

	@Column(name = "root_org_id")
	private Long rootOrgId;

	@Column(name = "org_id")
	private Long orgId;

	@Column(name = "name")
	private String name;

	@Column(name = "entity_type")
	private String entityType;

	@Column(name = "parent_id")
	private Long parentId;

	@Column(name = "layout_id")
	private int layoutId;

	@Column(name = "is_deleted")
	private Boolean isDeleted;

	@Column(name = "status")
	private String status;
	
	@Column(name = "is_rollup_calculation")
	private boolean isRollupCalculation;

}
