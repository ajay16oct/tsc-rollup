package com.logicladder.tscrollup.model;

import java.time.LocalDateTime;
import java.util.Set;

import javax.persistence.CascadeType;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.OneToMany;
import javax.persistence.Table;

import org.hibernate.annotations.Where;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Data
@Builder
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "device")
public class Device {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id")
	private Long id;

	@Column(name = "root_org_id")
	private Long rootOrgID;

	@Column(name = "org_id")
	private Long orgID;

	@Column(name = "site_id")
	private Long siteID;

	@Column(name = "name")
	private String name;

	@Column(name = "port")
	private Long port;

	@Column(name = "protocol")
	private String protocol;

	@Column(name = "timezone")
	private String timezone;

	@Column(name = "data_frequency")
	private Long dataFrequency;

	@Column(name = "serial_no")
	private String serialNo;

	@Column(name = "data_status")
	private String dataStatus;

	@Column(name = "working_status")
	private String workingStatus;

	@Column(name = "remote_calibration_status")
	private Boolean remoteCalibrationStatus;

	@Column(name = "app_key_id")
	private String appKeyID;

	@Column(name = "is_deleted")
	private Boolean isDeleted;

	@Column(name = "deletion_date")
	private LocalDateTime deletionDate;

	@Column(name = "status")
	private String status;

	@Column(name = "created_by")
	private Long createdBy;

	@Column(name = "last_updated_by")
	private Long lastUpdatedBy;

	@OneToMany(mappedBy = "device", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
	@Where(clause = "is_deleted != true")
	private Set<DeviceParameterInfo> deviceParameterList;
}
