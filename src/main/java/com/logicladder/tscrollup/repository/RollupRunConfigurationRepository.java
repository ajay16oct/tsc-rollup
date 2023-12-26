package com.logicladder.tscrollup.repository;

import java.util.List;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.logicladder.tscrollup.model.RollupRunConfiguration;

public interface RollupRunConfigurationRepository extends JpaRepository<RollupRunConfiguration, Long> {

	List<RollupRunConfiguration> findByEntityIdAndLayoutIdAndRollupConfigStd_IdAndSourceLoadAndOrderAndRollupIntervalKeyAndStatus(
			Long entityId, Long layoutId, Long rollupConfigStdId, String sourceLoad, int order, String rollupIntervalKey,
			String status);

	@Cacheable("rollupRunConfiguration")
	List<RollupRunConfiguration> findByStatusOrderByOrderAsc(String activeStatus);

	List<RollupRunConfiguration> findByParentEntityId(Long id);

	List<RollupRunConfiguration> findByLayoutIdAndStatusOrderByOrderAsc(Long layoutID , String activeStatus);

}
