package com.logicladder.tscrollup.repository;

import java.util.List;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.logicladder.tscrollup.model.EntityDeviceMapping;

public interface EntityDeviceMappingRepository extends JpaRepository<EntityDeviceMapping, Long> {

	boolean findByEntityId(Long entityId);

	@Cacheable("entityDeviceMap")
	List<EntityDeviceMapping> findByEntityIdAndPropertiesIsNotEmpty(Long entityId);

	boolean existsByEntityIdAndPropertiesIsNotEmpty(Long id);
}
