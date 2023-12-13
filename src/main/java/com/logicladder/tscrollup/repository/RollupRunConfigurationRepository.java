package com.logicladder.tscrollup.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.logicladder.tscrollup.model.RollupRunConfiguration;

public interface RollupRunConfigurationRepository extends JpaRepository<RollupRunConfiguration, Long> {

	boolean existsByOrgIdAndEntityIdAndLayoutId(int orgId, Long id, int layoutId);

	Optional<RollupRunConfiguration> findByOrgIdAndEntityIdAndLayoutIdAndRollupConfigStdIdAndParameterStdIdAndSourceOrLoadAndOrderAndRollupIntervalKeyAndRollupSrc(
			int orgId, Long entityId, int layoutId, int rollupConfigStdId, Long parameterStdId, String sourceOrLoad,
			int order , String rollupIntervalKey, String rollupSrc);

	List<RollupRunConfiguration> findAllByStatus(String activeStatus);
	
	RollupRunConfiguration findByEntityIdAndStatus(Long entityId, String activeStatus);

}
