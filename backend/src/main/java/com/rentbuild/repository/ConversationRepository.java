package com.rentbuild.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.rentbuild.entity.Conversation;

public interface ConversationRepository extends JpaRepository<Conversation, Long> {

    Optional<Conversation> findByVehicleIdAndRenterId(Long vehicleId, Long renterId);

    @EntityGraph(attributePaths = {"vehicle", "renter", "owner"})
    Optional<Conversation> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"vehicle", "renter", "owner"})
    @Query("select c from Conversation c where c.renter.id = :userId or c.owner.id = :userId "
            + "order by coalesce(c.lastMessageAt, c.createdAt) desc")
    List<Conversation> findForUser(@Param("userId") Long userId);
}
