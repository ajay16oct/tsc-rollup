package com.logicladder.tscrollup.DTO;

import com.logicladder.tscrollup.model.Entities;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor

public class EntityRollupHolderDTO implements Comparable<EntityRollupHolderDTO> {

	private Entities entity;
	private boolean isRollupRequired;
	private int order;
	private boolean isRollupFromDevice;
	private boolean isSource;
	private boolean isLoad;
//	private ShiftData shift;

	@Override
	public int compareTo(EntityRollupHolderDTO o) {
		return Integer.compare(order, o.getOrder());

	}

}
