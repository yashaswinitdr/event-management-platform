package com.eventmanagement.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/** Query parameters of GET /api/events. Every filter is optional, and all given filters must match. */
@Getter
@Setter
public class EventSearchRequest {
    /** Text to look for in the title or description. */
    @Size(max = 100)
    private String q;

    @Size(max = 50)
    private String category;

    @Size(max = 100)
    private String location;

    /** First start day to include. */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate from;

    /** Last start day to include. */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate to;

    @Min(0)
    private int page = 0;

    @Min(1)
    @Max(100)
    private int size = 20;
}
