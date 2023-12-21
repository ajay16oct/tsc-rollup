package com.logicladder.tscrollup.model;

import java.util.List;

import javax.persistence.Column;
import javax.persistence.FetchType;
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


@Table(name = "entity_device_mapping")
public class EntityDeviceMapping {

	@Id
	@GeneratedValue(strategy = GenerationType.AUTO)
	private Long id;

	@Column(name = "root_org_id")
	private Long rootOrgID;

	@Column(name = "org_id")
	private Long orgID;

	@OneToOne
	@JoinColumn(name = "entity_id", referencedColumnName = "id")
	private Entities entities;

	@OneToOne
	@JoinColumn(name = "device_id", referencedColumnName = "id")
	private Device device;

	@OneToMany(mappedBy = "entityDeviceMapping", fetch = FetchType.EAGER)
	@Where(clause = "is_deleted != true")
	private List<EntityDeviceMappingProperties> properties;

	@Column(name = "status")
	private String status;

	@Column(name = "is_deleted")
	private Boolean isDeleted;

	@Column(name = "created_by")
	private Long createdBy;

	@Column(name = "last_updated_by")
	private Long lastUpdatedBy;
}
