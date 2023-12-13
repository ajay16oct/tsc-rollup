package com.logicladder.tscrollup.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.logicladder.tscrollup.model.Device;

public interface DeviceRepository extends JpaRepository<Device, Long> {

	List<Device> findByDeviceParameterListParameterStdId(Long paramStdId);

}
