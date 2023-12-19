package com.logicladder.tscrollup.repository;

import java.util.List;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.logicladder.tscrollup.model.ParameterStd;
import com.logicladder.tscrollup.model.RollupConfigurationStd;
import com.logicladder.tscrollup.model.RollupRunConfiguration;

public interface RollupRunConfigurationRepository extends JpaRepository<RollupRunConfiguration, Long> {

	boolean existsByOrgIdAndEntityIdAndLayoutId(int orgId, Long id, Long layoutId);

	List<RollupRunConfiguration> findAllByStatus(String activeStatus);

	RollupRunConfiguration findByEntityIdAndStatus(Long entityId, String activeStatus);

	List<RollupRunConfiguration> findByOrgIdAndEntityIdAndLayoutIdAndRollupConfigStdIdAndParameterStdIdAndSourceLoadAndOrderAndRollupIntervalKeyAndRollupSrc(
			Long orgId, Long entityId, int layoutId, RollupConfigurationStd rollupConfigStd, ParameterStd parameterStd,
			String sourceOrLoad, int order, String rollupIntervalKey, String rollupSrc);

	List<RollupRunConfiguration> findByEntityIdAndStatusAndParameterStdId(Long id, String activeStatus,
			Long paramStdId);
	
	@Cacheable("rollupRunConfiguration")
	List<RollupRunConfiguration> findByStatusOrderByOrderDesc(String activeStatus);

	RollupRunConfiguration findByEntityIdAndParameterStd_IdAndSourceLoadAndRollupConfigStd_Priority(Long entityId,
			ParameterStd parameterStd, String sourceOrLoad, int i);

	List<RollupRunConfiguration> findByLayoutIdAndParameterStd_IdAndAndSourceLoadAndOrder(int layoutId,
			Long parameterStdId, String sourceOrLoad, int order);

}
