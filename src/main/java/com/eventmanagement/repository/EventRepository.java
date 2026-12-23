package com.eventmanagement.repository;

import com.eventmanagement.dto.response.EventSalesResponse;
import com.eventmanagement.entity.Event;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface EventRepository extends JpaRepository<Event, Long>, JpaSpecificationExecutor<Event> {
    Page<Event> findByOrganizerId(Long organizerId, Pageable pageable);
    Optional<Event> findByIdAndOrganizerId(Long id, Long organizerId);
    List<Event> findByStatus(Event.EventStatus status);

    @Override
    @EntityGraph(attributePaths = "organizer")
    Page<Event> findAll(Specification<Event> filter, Pageable pageable);

    /**
     * One subquery per number. Joining ticket types and orders in one query would repeat each order once per
     * ticket type and inflate the totals. Revenue adds up what buyers paid, not today's ticket price.
     */
    @Query(value = """
            select new com.eventmanagement.dto.response.EventSalesResponse(
                e.id, e.title, e.status, e.startDate,
                (select sum(t.quantity) from TicketType t where t.event = e),
                (select sum(t.quantity - t.available) from TicketType t where t.event = e),
                (select count(o) from Order o where o.event = e and o.paymentStatus <> 'CANCELLED'),
                (select sum(o.totalAmount) from Order o where o.event = e and o.paymentStatus <> 'CANCELLED'))
            from Event e
            order by e.startDate desc, e.id desc""",
            countQuery = "select count(e) from Event e")
    Page<EventSalesResponse> findSales(Pageable pageable);
}
