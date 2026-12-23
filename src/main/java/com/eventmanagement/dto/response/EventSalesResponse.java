package com.eventmanagement.dto.response;

import com.eventmanagement.entity.Event;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Sales of one event. Cancelled orders are not counted. */
public record EventSalesResponse(
        Long eventId,
        String title,
        Event.EventStatus status,
        LocalDateTime startDate,
        Long capacity,
        Long ticketsSold,
        Long orders,
        BigDecimal revenue
) {
    /** SQL sums are null when there are no rows. */
    public EventSalesResponse {
        capacity = capacity != null ? capacity : 0L;
        ticketsSold = ticketsSold != null ? ticketsSold : 0L;
        revenue = revenue != null ? revenue : BigDecimal.ZERO;
    }
}
