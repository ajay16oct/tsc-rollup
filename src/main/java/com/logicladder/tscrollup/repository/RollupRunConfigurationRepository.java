package com.logicladder.tscrollup.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.logicladder.tscrollup.model.ParameterStd;
import com.logicladder.tscrollup.model.RollupConfigurationStd;
import com.logicladder.tscrollup.model.RollupRunConfiguration;

public interface RollupRunConfigurationRepository extends JpaRepository<RollupRunConfiguration, Long> {

	boolean existsByOrgIdAndEntityIdAndLayoutId(int orgId, Long id, int layoutId);

	List<RollupRunConfiguration> findAllByStatus(String activeStatus);

	RollupRunConfiguration findByEntityIdAndStatus(Long entityId, String activeStatus);

	Optional<RollupRunConfiguration> findByOrgIdAndEntityIdAndLayoutIdAndRollupConfigStdIdAndParameterStdIdAndSourceOrLoadAndOrderAndRollupIntervalKeyAndRollupSrc(
			int orgId, Long entityId, int layoutId, RollupConfigurationStd rollupConfigStd, ParameterStd parameterStd,
			String sourceOrLoad, int order, String rollupIntervalKey, String rollupSrc);

}
