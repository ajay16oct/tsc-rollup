package com.logicladder.tscrollup.repository;

import java.util.List;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.logicladder.tscrollup.model.ParameterStd;
import com.logicladder.tscrollup.model.RollupRunConfiguration;

public interface RollupRunConfigurationRepository extends JpaRepository<RollupRunConfiguration, Long> {

	RollupRunConfiguration findByEntityIdAndParameterStd_IdAndSourceLoadAndRollupConfigStd_Priority(Long entityId,
			ParameterStd parameterStd, String sourceOrLoad, int i);

	List<RollupRunConfiguration> findByEntityIdAndLayoutIdAndRollupConfigStd_IdAndSourceLoadAndOrderAndRollupIntervalKeyAndStatus(
			Long entityId, int layoutId, Long rollupConfigStdId, String sourceLoad, int order, String rollupIntervalKey,
			String status);

	RollupRunConfiguration findByIdAndStatus(Long rollupConfigId, String status);

	List<RollupRunConfiguration> findByRollupSrcAndStatus(String rollupSrcDevice, String activeStatus);

	@Cacheable("rollupRunConfiguration")
	List<RollupRunConfiguration> findByStatus(String activeStatus);

	List<RollupRunConfiguration> findByParentEntityId(Long id);

}
