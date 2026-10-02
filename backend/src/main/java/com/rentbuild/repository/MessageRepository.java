package com.rentbuild.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.rentbuild.entity.Message;

public interface MessageRepository extends JpaRepository<Message, Long> {

    @EntityGraph(attributePaths = "sender")
    List<Message> findByConversationIdOrderBySentAtAscIdAsc(Long conversationId);

    @EntityGraph(attributePaths = "sender")
    @Query("select m from Message m where m.id in "
            + "(select max(m2.id) from Message m2 where m2.conversation.id in :ids group by m2.conversation.id)")
    List<Message> findLastMessages(@Param("ids") Collection<Long> conversationIds);

    @Query("select new com.rentbuild.repository.UnreadCount(m.conversation.id, count(m)) from Message m "
            + "where m.conversation.id in :ids and m.sender.id <> :userId and m.readAt is null "
            + "group by m.conversation.id")
    List<UnreadCount> countUnread(@Param("ids") Collection<Long> conversationIds, @Param("userId") Long userId);

    @Query("select count(m) from Message m where m.readAt is null and m.sender.id <> :userId "
            + "and (m.conversation.renter.id = :userId or m.conversation.owner.id = :userId)")
    long countAllUnread(@Param("userId") Long userId);

    @Modifying
    @Query("update Message m set m.readAt = :now where m.conversation.id = :conversationId "
            + "and m.sender.id <> :userId and m.readAt is null")
    int markRead(@Param("conversationId") Long conversationId, @Param("userId") Long userId,
                 @Param("now") LocalDateTime now);
}
