package com.logicladder.tscrollup.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.logicladder.tscrollup.model.RollupEntityDeviceMapping;

public interface RollupEntityDeviceMappingRepository extends JpaRepository<RollupEntityDeviceMapping, Long> {

	List<RollupEntityDeviceMapping> findByRollupConfigId(int rollupRunConfigid);


	boolean existsByDeviceIdAndRollupConfigId(Long deviceId, int rollupRunConfigId);

}
