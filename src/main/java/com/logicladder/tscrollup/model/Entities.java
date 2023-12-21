package com.logicladder.tscrollup.model;

import java.util.ArrayList;
import java.util.List;

import javax.persistence.Column;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.OneToMany;
import javax.persistence.OneToOne;
import javax.persistence.Table;

import org.hibernate.annotations.Where;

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

	@OneToOne
	@JoinColumn(name = "parent", referencedColumnName = "id")
	private Entities parent;
	
	@OneToMany(mappedBy = "parent")
	@Where(clause = "is_deleted != true")
	private List<Entities> children = new ArrayList<>();

	@Column(name = "layout_id")
	private int layoutId;

	@Column(name = "is_deleted")
	private Boolean isDeleted;

	@Column(name = "status")
	private String status;

	@Column(name = "is_rollup_calculation")
	private boolean isRollupCalculation;

}
