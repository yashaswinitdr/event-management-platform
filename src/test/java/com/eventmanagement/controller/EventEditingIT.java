package com.eventmanagement.controller;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Editing or deleting an event must never lose track of tickets that were already sold. */
class EventEditingIT extends ApiIntegrationTest {

    @Test
    void editingKeepsTheTicketTypeAndItsSoldCount() throws Exception {
        buy(3).andExpect(status().isOk());

        edit(existingType(20))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("New title"))
                .andExpect(jsonPath("$.ticketTypes", hasSize(1)))
                .andExpect(jsonPath("$.ticketTypes[0].id").value(ticketTypeId))
                .andExpect(jsonPath("$.ticketTypes[0].quantity").value(20))
                .andExpect(jsonPath("$.ticketTypes[0].available").value(17));
        assertThat(available()).isEqualTo(17);
    }

    @Test
    void quantityCannotDropBelowTicketsSold() throws Exception {
        buy(3).andExpect(status().isOk());

        edit(existingType(2)).andExpect(status().isConflict());

        assertThat(available()).isEqualTo(7);
        assertThat(title()).isEqualTo("Original title");
    }

    @Test
    void quantityCanDropToExactlyTicketsSold() throws Exception {
        buy(3).andExpect(status().isOk());

        edit(existingType(3)).andExpect(status().isOk());

        assertThat(available()).isZero();
    }

    @Test
    void ticketTypeWithSalesCannotBeRemoved() throws Exception {
        buy(1).andExpect(status().isOk());

        edit(newType("VIP", 5)).andExpect(status().isConflict());

        assertThat(available()).isEqualTo(9);
    }

    @Test
    void ticketTypeWithoutSalesCanBeReplacedByANewOne() throws Exception {
        edit(newType("VIP", 5))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ticketTypes", hasSize(1)))
                .andExpect(jsonPath("$.ticketTypes[0].id").isNumber())
                .andExpect(jsonPath("$.ticketTypes[0].name").value("VIP"))
                .andExpect(jsonPath("$.ticketTypes[0].available").value(5));
        assertThat(ticketTypeRepository.existsById(ticketTypeId)).isFalse();
    }

    @Test
    void ticketTypeIdFromAnotherEventIsRejected() throws Exception {
        edit("{\"id\": -1, \"name\": \"General\", \"price\": 25, \"quantity\": 10}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void eventWithSalesCannotBeDeleted() throws Exception {
        buy(1).andExpect(status().isOk());

        mockMvc.perform(as(organizer, delete("/api/events/" + eventId))).andExpect(status().isConflict());

        assertThat(eventRepository.existsById(eventId)).isTrue();
    }

    @Test
    void eventWithoutSalesCanBeDeleted() throws Exception {
        mockMvc.perform(as(organizer, delete("/api/events/" + eventId))).andExpect(status().isNoContent());

        assertThat(eventRepository.existsById(eventId)).isFalse();
    }

    @Test
    void stockStaysCorrectWhenPeopleBuyWhileTheEventIsEdited() throws Exception {
        int buyers = 20;
        int edits = 10;
        edit(existingType(100)).andExpect(status().isOk());

        List<Callable<ResultActions>> requests = new ArrayList<>();
        for (int i = 0; i < buyers; i++) {
            requests.add(() -> buy(1));
        }
        for (int i = 1; i <= edits; i++) {
            // Every edit sets a different quantity. Without a change Hibernate would skip the UPDATE.
            int quantity = 100 + i;
            requests.add(() -> edit(existingType(quantity)));
        }
        assertThat(sendAtOnce(requests)).containsOnly(200);

        int finalQuantity = jdbc.queryForObject("select quantity from ticket_types where id = ?", Integer.class, ticketTypeId);
        assertThat(finalQuantity - available()).as("tickets counted as sold").isEqualTo(buyers);
    }

    private ResultActions edit(String ticketTypeJson) throws Exception {
        return mockMvc.perform(as(organizer, put("/api/events/" + eventId))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"title": "New title", "location": "Test", "startDate": "2030-06-01T18:00:00",
                         "endDate": "2030-06-01T23:00:00", "ticketTypes": [%s]}""".formatted(ticketTypeJson)));
    }

    private String existingType(int quantity) {
        return "{\"id\": %d, \"name\": \"General\", \"price\": 25, \"quantity\": %d}".formatted(ticketTypeId, quantity);
    }

    private String newType(String name, int quantity) {
        return "{\"name\": \"%s\", \"price\": 80, \"quantity\": %d}".formatted(name, quantity);
    }

    private String title() {
        return jdbc.queryForObject("select title from events where id = ?", String.class, eventId);
    }
}
