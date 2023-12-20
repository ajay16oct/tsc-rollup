package com.logicladder.tscrollup.repository;

import com.logicladder.tscrollup.model.Entities;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EntityRepository extends JpaRepository<Entities, Long> {

	Optional<Entities> findById(int entityId);

	boolean existsByParentId(Long id);

	List<Entities> findAllByStatusAndLayoutId(String activeStatus, Long layoutId);

	List<Entities> findByParentIdAndStatus(Long entityId, String activeStatus);

}
