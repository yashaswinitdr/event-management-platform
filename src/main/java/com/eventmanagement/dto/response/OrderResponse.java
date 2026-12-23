package com.eventmanagement.dto.response;

import com.eventmanagement.entity.Event;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Builder
public class OrderResponse {
    private Long orderId;
    private String status;
    private Long eventId;
    private String eventTitle;
    private Event.EventStatus eventStatus;
    private LocalDateTime createdAt;
    private BigDecimal totalAmount;
    private List<TicketResponse> tickets;
}
