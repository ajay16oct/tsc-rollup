package com.logicladder.tscrollup.model;

import java.util.List;

import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.OneToMany;
import javax.persistence.Table;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Table(name = "layout")
@javax.persistence.Entity

public class Layout {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private Long rootOrgId;

	private Long orgId;

	private String name;

	private String description;

	private short isDefault;

	private Boolean isDeleted;

	private String status;

	private Long createdBy;

	private Long lastUpdatedBy;

	@OneToMany(fetch = FetchType.EAGER)
	@JoinColumn(name = "layout_id", referencedColumnName = "id")
	private List<Entities> entities;

}
