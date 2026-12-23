package com.eventmanagement.controller;

import com.eventmanagement.dto.response.EventResponse;
import com.eventmanagement.dto.response.PageResponse;
import com.eventmanagement.service.CurrentUserService;
import com.eventmanagement.service.EventService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** An organizer's own events in every status. The public endpoints under /api/events only show published ones. */
@RestController
@RequestMapping("/api/organizer/events")
@PreAuthorize("hasRole('ORGANIZER')")
public class OrganizerController {

    private final EventService eventService;
    private final CurrentUserService currentUserService;

    public OrganizerController(EventService eventService, CurrentUserService currentUserService) {
        this.eventService = eventService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public ResponseEntity<PageResponse<EventResponse>> listMyEvents(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return ResponseEntity.ok(eventService.getEventsOf(currentUserService.getCurrentUser(), page, size));
    }

    @GetMapping("/{id}")
    public ResponseEntity<EventResponse> getMyEvent(@PathVariable Long id) {
        return ResponseEntity.ok(eventService.getEventOf(currentUserService.getCurrentUser(), id));
    }
}
