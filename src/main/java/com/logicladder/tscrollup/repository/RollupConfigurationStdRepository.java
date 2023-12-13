package com.logicladder.tscrollup.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.logicladder.tscrollup.model.RollupConfigurationStd;

import java.util.List;

public interface RollupConfigurationStdRepository extends JpaRepository<RollupConfigurationStd, Long> {
	
	List<RollupConfigurationStd> findAllByStatus(String status);

}
