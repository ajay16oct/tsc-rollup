package com.logicladder.tscrollup.repository;

import com.logicladder.tscrollup.model.Entity;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EntityRepository extends JpaRepository<Entity, Long> {

	Optional<Entity> findById(int entityId);

	List<Entity> findAllByStatusAndIsRollupCalculation(String status, boolean isRollupCalculation);

	boolean existsByParentId(Long id);

	List<Entity> findAllByStatusAndIsRollupCalculationAndLayoutId(String activeStatus, boolean rollupStatus,
			Long layotuId);

	List<Entity> findByParentIdAndStatus(Long entityId, String activeStatus);

}
