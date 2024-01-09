package com.logicladder.tscrollup.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.logicladder.tscrollup.model.ParameterLastArrived;
import com.logicladder.tscrollup.model.ParameterLastArrivedPK;

public interface ParameterLastArrivedRepo extends JpaRepository<ParameterLastArrived, ParameterLastArrivedPK> {

    Optional<ParameterLastArrived> findById(ParameterLastArrivedPK id);

}
