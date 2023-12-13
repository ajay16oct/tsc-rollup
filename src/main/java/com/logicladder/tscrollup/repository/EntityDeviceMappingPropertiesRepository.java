package com.logicladder.tscrollup.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.logicladder.tscrollup.model.EntityDeviceMappingProperties;

public interface EntityDeviceMappingPropertiesRepository extends JpaRepository<EntityDeviceMappingPropertiesRepository, Long> {

	 List<EntityDeviceMappingProperties> findByIdIn(List<Long> appMappingIds); 
	
}
