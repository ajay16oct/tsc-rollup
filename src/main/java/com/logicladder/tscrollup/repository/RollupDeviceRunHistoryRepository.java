package com.logicladder.tscrollup.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.logicladder.tscrollup.model.RollupDeviceRunHistory;

public interface RollupDeviceRunHistoryRepository extends JpaRepository<RollupDeviceRunHistory, Long> {

	List<RollupDeviceRunHistory> findByRollupRunConfiguration(Long rollupConfigId);

	boolean existsByDeviceIdAndRollupRunConfiguration(Long deviceId, Long long1);

}
