package com.rentbuild.repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.rentbuild.entity.Booking;
import com.rentbuild.entity.BookingStatus;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    @Query("select b.vehicle.id from Booking b where b.id = :id")
    Optional<Long> findVehicleIdById(@Param("id") Long id);

    @Query("select count(b) > 0 from Booking b where b.vehicle.id = :vehicleId and b.status in :statuses "
            + "and b.startDate <= :endDate and b.endDate >= :startDate and b.id <> :excludeId")
    boolean existsOverlap(@Param("vehicleId") Long vehicleId,
                          @Param("statuses") Collection<BookingStatus> statuses,
                          @Param("startDate") LocalDate startDate,
                          @Param("endDate") LocalDate endDate,
                          @Param("excludeId") Long excludeId);

    @Query("select count(b) > 0 from Booking b where b.vehicle.id = :vehicleId and b.renter.id = :renterId "
            + "and b.status = com.rentbuild.entity.BookingStatus.PENDING "
            + "and b.startDate <= :endDate and b.endDate >= :startDate")
    boolean existsPendingOverlapForRenter(@Param("vehicleId") Long vehicleId,
                                          @Param("renterId") Long renterId,
                                          @Param("startDate") LocalDate startDate,
                                          @Param("endDate") LocalDate endDate);

    List<Booking> findByVehicleIdAndStatus(Long vehicleId, BookingStatus status);

    List<Booking> findByVehicleIdAndStatusInAndEndDateGreaterThanEqualOrderByStartDate(
            Long vehicleId, Collection<BookingStatus> statuses, LocalDate date);

    boolean existsByVehicleIdAndStatusInAndEndDateGreaterThanEqual(
            Long vehicleId, Collection<BookingStatus> statuses, LocalDate date);

    @EntityGraph(attributePaths = {"vehicle", "vehicle.owner", "renter"})
    List<Booking> findByRenterIdOrderByCreatedAtDesc(Long renterId);

    @EntityGraph(attributePaths = {"vehicle", "vehicle.owner", "renter"})
    List<Booking> findByVehicleOwnerIdOrderByCreatedAtDesc(Long ownerId);

    @EntityGraph(attributePaths = {"vehicle", "vehicle.owner", "renter"})
    List<Booking> findByVehicleOwnerIdAndStatusOrderByCreatedAtDesc(Long ownerId, BookingStatus status);

    @EntityGraph(attributePaths = {"vehicle", "vehicle.owner", "renter"})
    Optional<Booking> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"vehicle", "vehicle.owner", "renter"})
    Page<Booking> findAllBy(Pageable pageable);

    @EntityGraph(attributePaths = {"vehicle", "vehicle.owner", "renter"})
    Page<Booking> findByStatus(BookingStatus status, Pageable pageable);

    long countByVehicleOwnerIdAndStatus(Long ownerId, BookingStatus status);

    long countByRenterIdAndStatus(Long renterId, BookingStatus status);

    @Query("select b.id from Booking b where b.status = com.rentbuild.entity.BookingStatus.APPROVED "
            + "and b.approvedUntil < :now")
    List<Long> findOverduePaymentIds(@Param("now") LocalDateTime now);

    @Query("select b.id from Booking b where b.status = com.rentbuild.entity.BookingStatus.PENDING "
            + "and b.startDate < :today")
    List<Long> findStalePendingIds(@Param("today") LocalDate today);
}
