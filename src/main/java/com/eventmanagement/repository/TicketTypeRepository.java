package com.eventmanagement.repository;

import com.eventmanagement.entity.TicketType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TicketTypeRepository extends JpaRepository<TicketType, Long> {
    List<TicketType> findByEventId(Long eventId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from TicketType t where t.id = :id")
    Optional<TicketType> findByIdForUpdate(@Param("id") Long id);

    /** Ordered by id, so two transactions always lock the same rows in the same order and cannot deadlock. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from TicketType t where t.event.id = :eventId order by t.id")
    List<TicketType> findByEventIdForUpdate(@Param("eventId") Long eventId);

    /** The database adds to its own current value in one statement, so there is no stale stock to overwrite. */
    @Modifying
    @Query("update TicketType t set t.available = t.available + :count where t.id = :id")
    void returnToStock(@Param("id") Long id, @Param("count") int count);
}
