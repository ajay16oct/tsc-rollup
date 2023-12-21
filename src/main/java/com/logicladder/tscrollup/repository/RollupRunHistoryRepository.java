package com.logicladder.tscrollup.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.logicladder.tscrollup.model.RollupRunConfiguration;
import com.logicladder.tscrollup.model.RollupRunHistory;

public interface RollupRunHistoryRepository extends JpaRepository<RollupRunHistory, Long> {

	RollupRunHistory findFirstByRollupRunConfigOrderByLastRunAtDesc(RollupRunConfiguration rollupRunConfig);

	RollupRunHistory findFirstByRollupRunConfig_IdOrderByLastRunAtDesc(Long id);

}
