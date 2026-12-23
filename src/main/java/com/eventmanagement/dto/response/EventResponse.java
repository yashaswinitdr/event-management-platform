package com.eventmanagement.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import com.eventmanagement.entity.Event;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Builder
public class EventResponse {
    private Long id;
    private Long organizerId;
    private String title;
    @Schema(nullable = true)
    private String description;
    private String location;
    @Schema(nullable = true)
    private String venueName;
    private LocalDateTime startDate;
    private LocalDateTime endDate;
    @Schema(description = "Zone of the start and end", example = "America/New_York")
    private String timeZone;
    private Event.EventStatus status;
    @Schema(nullable = true)
    private String category;
    @Schema(nullable = true)
    private Integer maxAttendees;
    private List<TicketTypeResponse> ticketTypes;
}
