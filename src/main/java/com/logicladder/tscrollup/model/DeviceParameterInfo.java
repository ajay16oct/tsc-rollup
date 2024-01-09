package com.logicladder.tscrollup.model;

import java.time.LocalDateTime;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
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
@Table(name = "device_parameter_info")
public class DeviceParameterInfo {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id")
	private Long id;

	@Column(name = "root_org_id")
	private Long rootOrgID;

	@Column(name = "org_id")
	private Long orgID;

	@ManyToOne
	@JoinColumn(name = "device_id", referencedColumnName = "id")
	private Device device;

	@OneToOne
	@JoinColumn(name = "parameter_std_id", referencedColumnName = "id")
	private ParameterStd parameterStd;
//
//	@OneToOne(mappedBy = "deviceParameterInfo")
//	private ParameterLastArrived parameterLastArrived;

	@Column(name = "reset_value")
	private Double resetValue;

	@Column(name = "app_key_id")
	private String appKeyID;

	@Column(name = "is_deleted")
	private Boolean isDeleted;

	@Column(name = "deletion_date")
	private LocalDateTime deletionDate;

	@Column(name = "status")
	private String status;
	
	@Column(name = "creation_date")
	private LocalDateTime creationDate;

	@Column(name = "created_by")
	private Long createdBy;

	@Column(name = "last_updated_by")
	private Long lastUpdatedBy;

}
