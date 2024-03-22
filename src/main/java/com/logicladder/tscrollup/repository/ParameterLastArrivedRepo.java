package com.logicladder.tscrollup.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.logicladder.tscrollup.model.ParameterLastArrived;

public interface ParameterLastArrivedRepo extends JpaRepository<ParameterLastArrived, Long> {

	Optional<ParameterLastArrived> findById(Long id);

}
