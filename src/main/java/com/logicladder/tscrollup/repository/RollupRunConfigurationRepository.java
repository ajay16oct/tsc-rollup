package com.logicladder.tscrollup.repository;

import java.util.List;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.logicladder.tscrollup.model.ParameterStd;
import com.logicladder.tscrollup.model.RollupRunConfiguration;

public interface RollupRunConfigurationRepository extends JpaRepository<RollupRunConfiguration, Long> {

	@Cacheable("rollupRunConfiguration")
	List<RollupRunConfiguration> findByStatusOrderByOrderDesc(String activeStatus);

	RollupRunConfiguration findByEntityIdAndParameterStd_IdAndSourceLoadAndRollupConfigStd_Priority(Long entityId,
			ParameterStd parameterStd, String sourceOrLoad, int i);

	List<RollupRunConfiguration> findByLayoutIdAndParameterStd_IdAndAndSourceLoadAndOrder(int layoutId,
			Long parameterStdId, String sourceOrLoad, int order);

	List<RollupRunConfiguration> findByEntityIdAndLayoutIdAndRollupConfigStd_IdAndSourceLoadAndOrderAndRollupIntervalKeyAndStatus(
			Long entityId, int layoutId, Long rollupConfigStdId, String sourceLoad, int order, String rollupIntervalKey,
			String status);

	RollupRunConfiguration findByIdAndStatus(Long rollupConfigId, String status);

	List<RollupRunConfiguration> findByEntityIdAndStatusAndRollupIntervalKey(Long id, String activeStatus,
			String intervalKey);

	List<RollupRunConfiguration> findByRollupSourceAndStatus(String rollupSrcDevice, String activeStatus);

}
