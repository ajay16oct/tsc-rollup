package com.logicladder.tscrollup.model;


import java.time.LocalDateTime;
import java.time.LocalTime;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "shift_data")
public class ShiftData {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id")
	private Long id;

	@Column(name = "org_id")
	private Long orgID;

	@Column(name = "root_org_id")
	private Long rootOrgID;

	@Column(name = "name")
	private String name;

	@Column(name = "shift_key")
	private String shiftKey;

	@Column(name = "status")
	private String status;

	@Column(name = "start_on")
	private LocalTime startOn;

	@Column(name = "end_on")
	private LocalTime endOn;

	@Column(name = "duration")
	private LocalTime duration;

	@Column(name = "created_by")
	private Long createdBy;

	@Column(name = "creation_date")
	private LocalDateTime creationDate;

	@Column(name = "last_updated_by")
	private Long lastUpdatedBy;

	@Column(name = "last_updation_date")
	private LocalDateTime lastUpdationDate;

}
