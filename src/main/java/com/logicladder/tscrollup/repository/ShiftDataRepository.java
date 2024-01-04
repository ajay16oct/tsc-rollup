package com.logicladder.tscrollup.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.logicladder.tscrollup.model.ShiftData;

public interface ShiftDataRepository extends JpaRepository<ShiftData, Long> {

	boolean existsByOrgID(Long orgId);

}
