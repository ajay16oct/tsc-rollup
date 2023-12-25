package com.logicladder.tscrollup.model;

import java.time.LocalDateTime;

import javax.persistence.Column;
import javax.persistence.EmbeddedId;
import javax.persistence.Entity;
import javax.persistence.JoinColumn;
import javax.persistence.MapsId;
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
@Table(name = "parameter_last_arrived")
public class ParameterLastArrived {

	@EmbeddedId
	ParameterLastArrivedPK parameterLastArrivedPK;
	

    @OneToOne
    @MapsId("device_id")
    @JoinColumn(name = "device_id")
    private DeviceParameterInfo deviceParameterInfo;

	@Column(name = "last_arrived_at")
	private LocalDateTime lastArrivedAt;

	@Column(name = "status")
	private String status;

	@Column(name = "creation_date")
	private LocalDateTime creationDate;

	@Column(name = "created_by")
	private Long createdBy;

	@Column(name = "last_updated_by")
	private Long lastUpdatedBy;
}
