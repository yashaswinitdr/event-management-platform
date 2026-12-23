package com.eventmanagement.dto.response;

import org.springframework.data.domain.Page;

import java.util.List;

/** One page of a list. Our own type, so the JSON does not depend on Spring's internal Page class. */
public record PageResponse<T>(List<T> items, int page, int size, long totalItems, int totalPages) {

    public static <T> PageResponse<T> of(Page<T> page) {
        return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }
}
