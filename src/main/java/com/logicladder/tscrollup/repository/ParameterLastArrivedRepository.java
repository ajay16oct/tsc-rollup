package com.logicladder.tscrollup.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.logicladder.tscrollup.model.ParameterLastArrived;

public interface ParameterLastArrivedRepository extends JpaRepository<ParameterLastArrived, Long> {

//	ParameterLastArrived findByDeviceIdAndDeviceParamInfo(Long deviceId, Long deviceParamInfoId);
//
//	ParameterLastArrived findByDeviceParamInfo(Long id);

}
