package com.logicladder.tscrollup.model;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Table (name = "timezone_v")
@Entity

public class TimezoneView {
	
	@Id
	private Long Id;
	
	@Column(name = "country_code")
	private String countryCode;

	@Column(name = "gmt_offset")
	private String gmtOffset;
	
	@Column(name = "dst_offset")
	private String dstOffset;
	
	@Column(name = "raw_offset")
	private String rawOffset;
	
	@Column(name = "status")
	private String status;
}
