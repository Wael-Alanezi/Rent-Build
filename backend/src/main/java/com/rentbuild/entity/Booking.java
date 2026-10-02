package com.rentbuild.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.rentbuild.config.ClockConfig;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "bookings")
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vehicle_id", nullable = false)
    private Vehicle vehicle;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "renter_id", nullable = false)
    private User renter;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(nullable = false)
    private int days;

    @Column(name = "price_per_day", nullable = false, precision = 10, scale = 2)
    private BigDecimal pricePerDay;

    @Column(name = "total_cost", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalCost;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 12)
    private BookingStatus status = BookingStatus.PENDING;

    @Column(name = "decided_at")
    private LocalDateTime decidedAt;

    @Column(name = "approved_until")
    private LocalDateTime approvedUntil;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected Booking() {
    }

    public Booking(Vehicle vehicle, User renter, LocalDate startDate, LocalDate endDate, int days,
                   BigDecimal pricePerDay, BigDecimal totalCost) {
        this.vehicle = vehicle;
        this.renter = renter;
        this.startDate = startDate;
        this.endDate = endDate;
        this.days = days;
        this.pricePerDay = pricePerDay;
        this.totalCost = totalCost;
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now(ClockConfig.ZONE);
        }
    }

    public boolean overlaps(LocalDate otherStart, LocalDate otherEnd) {
        return !startDate.isAfter(otherEnd) && !otherStart.isAfter(endDate);
    }

    public void approve(LocalDateTime now, LocalDateTime payBy) {
        status = BookingStatus.APPROVED;
        decidedAt = now;
        approvedUntil = payBy;
    }

    public void reject(LocalDateTime now) {
        status = BookingStatus.REJECTED;
        decidedAt = now;
    }

    public void cancel(LocalDateTime now) {
        status = BookingStatus.CANCELLED;
        decidedAt = now;
    }

    public void expire(LocalDateTime now) {
        status = BookingStatus.EXPIRED;
        decidedAt = now;
    }

    public void confirm() {
        status = BookingStatus.CONFIRMED;
    }

    public boolean isPaymentWindowOpen(LocalDateTime now) {
        return status == BookingStatus.APPROVED && approvedUntil != null && now.isBefore(approvedUntil);
    }

    public Long getId() {
        return id;
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public User getRenter() {
        return renter;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public int getDays() {
        return days;
    }

    public BigDecimal getPricePerDay() {
        return pricePerDay;
    }

    public BigDecimal getTotalCost() {
        return totalCost;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public LocalDateTime getDecidedAt() {
        return decidedAt;
    }

    public LocalDateTime getApprovedUntil() {
        return approvedUntil;
    }

    public void setApprovedUntil(LocalDateTime approvedUntil) {
        this.approvedUntil = approvedUntil;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
