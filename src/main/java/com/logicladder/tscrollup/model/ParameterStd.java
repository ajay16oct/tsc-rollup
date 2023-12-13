package com.logicladder.tscrollup.model;

import java.io.Serializable;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;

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
@Table(name = "parameter_std")
public class ParameterStd implements Serializable {

	private static final long serialVersionUID = 1L;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id")
	private Long id;

	@Column(name = "name")
	private String name;

	@Column(name = "type")
	private String type;

	@Column(name = "label")
	private String label;

	@Column(name = "mtype")
	private String mType;

	@Column(name = "param_key")
	private String paramKey;

	@Column(name = "param_metric")
	private String paramMetric;

	@Column(name = "is_counter")
	private boolean isCounter;

	@Column(name = "is_alert_enabled")
	private boolean isAlertEnabled;

	@Column(name = "molecular_weight")
	private Double molecularWeight;

	@Column(name = "is_virtual_parameter")
	private boolean isVirtualParameter;

	@Column(name = "show_widget")
	private boolean showWidget;

	@Column(name = "format")
	private String format;

	@Column(name = "pick_first_occurence")
	private boolean pickFirstOccurence;

	@Column(name = "data_store_type")
	private String dataStoreType;

	@Column(name = "is_negative_value_allowed")
	private boolean isNegativeValueAllowed;

	@Column(name = "status")
	private String status;

	@Column(name = "created_by")
	private Long createdBy;

	@Column(name = "last_updated_by")
	private Long lastUpdatedBy;

}
