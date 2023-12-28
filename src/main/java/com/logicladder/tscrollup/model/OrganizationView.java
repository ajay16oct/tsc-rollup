package com.logicladder.tscrollup.model;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.OneToOne;
import javax.persistence.Table;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Table(name = "organization_v")
@Entity

public class OrganizationView {
	
	@Id
	@Column(name = "id")
	private Long Id;

	@Column(name = "name")
	private String orgName;

	@Column(name = "type")
	private String orgType;

	@OneToOne
	@JoinColumn(name = "root_org_id")
	private OrganizationView rootOrgId;

	@OneToOne
	@JoinColumn(name = "time_zone_id", referencedColumnName = "id")
	private TimezoneView timeZone;

	@Column(name = "status")
	private Boolean status;
}
