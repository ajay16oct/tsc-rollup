package com.logicladder.tscrollup.repository;

import java.util.List;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.logicladder.tscrollup.model.Device;

public interface DeviceRepository extends JpaRepository<Device, Long> {
	
	@Cacheable("device")
	List<Device> findByDeviceParameterListParameterStdId(Long paramStdId);

}
