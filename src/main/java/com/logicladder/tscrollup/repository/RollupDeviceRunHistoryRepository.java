package com.logicladder.tscrollup.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.logicladder.tscrollup.model.RollupDeviceRunHistory;

public interface RollupDeviceRunHistoryRepository extends JpaRepository<RollupDeviceRunHistory, Long> {

	RollupDeviceRunHistory findByDeviceIdAndRollupRunConfigurationId(Long deviceId, Long rollUpRunConfigId);

}
