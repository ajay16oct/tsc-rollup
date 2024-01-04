package com.logicladder.tscrollup.repository;

import java.util.List;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.logicladder.tscrollup.model.RollupRunConfiguration;

public interface RollupRunConfigurationRepository extends JpaRepository<RollupRunConfiguration, Long> {

	@Cacheable("rollupRunConfiguration")
	List<RollupRunConfiguration> findByStatusOrderByOrderAsc(String activeStatus);

	List<RollupRunConfiguration> findByLayoutIdAndStatusOrderByOrderAsc(Long layoutID, String activeStatus);

	List<RollupRunConfiguration> findByParentEntityIdAndIntervalKey(Long entityId, String intervalKey);

	List<RollupRunConfiguration> findByEntityIdAndLayoutIdAndRollupConfigStd_IdAndSourceLoadAndOrderAndRollupIntervalKeyAndIsShiftAndStatus(
			Long entityId, Long layoutId, Long id, String sourceLoad, int order, String rollupIntervalKey,
			boolean isShift, String activeStatus);

}
