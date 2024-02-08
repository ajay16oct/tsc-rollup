package com.logicladder.tscrollup.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.logicladder.tscrollup.model.Layout;

public interface LayoutRepository extends JpaRepository<Layout, Long> {

	List<Layout> findAllByStatusAndIsDefault(String status, boolean isDefault);

	List<Layout> findByIdAndStatus(Long layoutID, String activeStatus);

}
