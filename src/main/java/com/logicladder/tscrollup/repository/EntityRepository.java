package com.logicladder.tscrollup.repository;

import com.logicladder.tscrollup.model.Entities;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EntityRepository extends JpaRepository<Entities, Long> {

	Optional<Entities> findById(int entityId);

	List<Entities> findAllByStatusAndIsRollupCalculation(String status, boolean isRollupCalculation);

	boolean existsByParentId(Long id);

	List<Entities> findAllByStatusAndIsRollupCalculationAndLayoutId(String activeStatus, boolean rollupStatus,
			Long layotuId);

	List<Entities> findByParentIdAndStatus(Long entityId, String activeStatus);

}
