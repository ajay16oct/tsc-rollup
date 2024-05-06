package com.logicladder.tscrollup.repository;

import java.util.List;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.logicladder.tscrollup.model.EntityDeviceMapping;

public interface EntityDeviceMappingRepository extends JpaRepository<EntityDeviceMapping, Long> {

	@Cacheable("entityDeviceMap")
	List<EntityDeviceMapping> findByEntities_IdAndStatus(Long entityId, String status);

}
