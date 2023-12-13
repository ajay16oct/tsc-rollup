package com.logicladder.tscrollup.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.logicladder.tscrollup.model.RollupEntityDeviceMapping;

public interface RollupEntityDeviceParamMappingRepository extends JpaRepository<RollupEntityDeviceMapping, Long>{

	boolean existsByDeviceIdAndParameterStdId(Long deviceId, Long parameterStdId);
	
	
}
