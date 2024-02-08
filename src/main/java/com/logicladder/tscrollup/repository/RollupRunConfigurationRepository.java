package com.logicladder.tscrollup.repository;

import java.util.List;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.logicladder.tscrollup.model.RollupRunConfiguration;
import com.logicladder.tscrollup.model.ShiftData;

public interface RollupRunConfigurationRepository extends JpaRepository<RollupRunConfiguration, Long> {

	@Cacheable("rollupRunConfiguration")
	List<RollupRunConfiguration> findByStatus(String activeStatus);

	List<RollupRunConfiguration> findByLayoutIdAndStatus(Long layoutID, String activeStatus);

	List<RollupRunConfiguration> findByParentEntityIdAndIntervalKeyAndParameterStd_Id(Long entityId, String intervalKey, Long parameterStdID);

	List<RollupRunConfiguration> findByEntityIdAndLayoutIdAndRollupConfigStd_IdAndSourceLoadAndProcessOrderAndIntervalKeyAndShiftDataAndStatus(
			Long entityId, Long layoutId, Long id, String sourceLoad, int processOrder, String rollupIntervalKey,
			ShiftData shift, String activeStatus);

}
