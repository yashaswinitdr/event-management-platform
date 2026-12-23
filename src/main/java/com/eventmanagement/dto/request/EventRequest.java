package com.eventmanagement.dto.request;

import com.eventmanagement.entity.Event;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class EventRequest {
    // The maximum lengths are the column sizes in the database.
    @NotBlank
    @Size(max = 255)
    private String title;

    private String description;

    @NotBlank
    @Size(max = 255)
    private String location;

    @Size(max = 255)
    private String venueName;

    @NotNull
    private LocalDateTime startDate;

    @NotNull
    private LocalDateTime endDate;

    @Schema(description = "Zone of the start and end. If it is left out, a new event uses UTC and an existing one keeps its zone.",
            example = "America/New_York")
    private String timeZone;

    private Event.EventStatus status;

    @Size(max = 50)
    private String category;

    private Integer maxAttendees;

    @Valid
    private List<TicketTypeRequest> ticketTypes = new ArrayList<>();
}
