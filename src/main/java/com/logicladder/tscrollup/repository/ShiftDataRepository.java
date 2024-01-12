package com.logicladder.tscrollup.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.logicladder.tscrollup.model.ShiftData;

public interface ShiftDataRepository extends JpaRepository<ShiftData, Long> {

	List<ShiftData> findByOrgID(Long orgId);

}
