package com.logicladder.tscrollup.responseDTO;

import java.util.List;
import java.util.Map;

import lombok.Data;

@Data
public class RollupEntityDataResponseDTO {

    private Long orgID;
    private Long entityID;
    private String entityName;
    private String paramName;
    private String paramLabel;
    private String conversion;
    private String entityTypeFilter;
    private String status;
    private String minValue;
    private String maxValue;
    private String avgValue;
    private String unit;
    private String dsAgg;
    private String agg;
    private String sourceOrLoad;
    private String sourceLoadType;
    private List<Map<String, String>> data;
}

