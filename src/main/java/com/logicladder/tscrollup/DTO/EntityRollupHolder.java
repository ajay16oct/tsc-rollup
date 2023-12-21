package com.logicladder.tscrollup.DTO;

import com.logicladder.tscrollup.model.Entities;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor

public class EntityRollupHolder implements Comparable<EntityRollupHolder> {

	private Entities entity;
	private boolean isRollupRequired;
	private int order;
	private boolean isRollupFromDevice;

	@Override
	public int compareTo(EntityRollupHolder o) {
		return Integer.compare(order, o.getOrder());

	}

}
