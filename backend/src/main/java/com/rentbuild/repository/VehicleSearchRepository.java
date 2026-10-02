package com.rentbuild.repository;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import com.rentbuild.entity.Vehicle;

public interface VehicleSearchRepository {

    List<Vehicle> findPagePlusOne(Specification<Vehicle> spec, Pageable pageable);

    long countUpTo(Specification<Vehicle> spec, int limit);
}
