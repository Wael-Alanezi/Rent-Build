package com.rentbuild.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.rentbuild.entity.Vehicle;

import jakarta.persistence.LockModeType;

public interface VehicleRepository extends JpaRepository<Vehicle, Long>, JpaSpecificationExecutor<Vehicle> {

    @EntityGraph(attributePaths = "owner")
    List<Vehicle> findByOwnerIdAndDeletedAtIsNullOrderByCreatedAtDesc(Long ownerId);

    @EntityGraph(attributePaths = "owner")
    Optional<Vehicle> findWithOwnerById(Long id);

    @EntityGraph(attributePaths = "owner")
    List<Vehicle> findWithOwnerByIdIn(List<Long> ids);

    @Override
    @EntityGraph(attributePaths = "owner")
    Page<Vehicle> findAll(Specification<Vehicle> spec, Pageable pageable);

    @EntityGraph(attributePaths = "owner")
    Page<Vehicle> findByDeletedAtIsNull(Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Vehicle v where v.id = :id")
    Optional<Vehicle> findByIdForUpdate(@Param("id") Long id);
}
