package com.rentbuild.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.rentbuild.entity.VehiclePhoto;

public interface VehiclePhotoRepository extends JpaRepository<VehiclePhoto, Long> {

    @Query("select new com.rentbuild.repository.PhotoRef(p.vehicle.id, p.id) from VehiclePhoto p "
            + "where p.vehicle.id in :vehicleIds order by p.sortOrder, p.id")
    List<PhotoRef> findRefsByVehicleIds(@Param("vehicleIds") Collection<Long> vehicleIds);

    long countByVehicleId(Long vehicleId);

    @Query("select coalesce(max(p.sortOrder), 0) from VehiclePhoto p where p.vehicle.id = :vehicleId")
    int findMaxSortOrder(@Param("vehicleId") Long vehicleId);

    Optional<VehiclePhoto> findByIdAndVehicleId(Long id, Long vehicleId);
}
