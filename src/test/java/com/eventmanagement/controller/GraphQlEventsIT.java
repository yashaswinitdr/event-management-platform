package com.eventmanagement.controller;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** GraphQL queries through the whole application, with events from the real database. */
class GraphQlEventsIT extends ApiIntegrationTest {

    @Test
    void listReturnsPublishedEventsWithDatesAndTicketTypes() throws Exception {
        jdbc.update("update events set start_date = '2031-05-10 20:00', end_date = '2031-05-10 23:00' where id = ?", eventId);

        query("{ events { id startDate endDate ticketTypes { name available } } }")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errors").doesNotExist())
                .andExpect(jsonPath(myEvent(), hasSize(1)))
                .andExpect(jsonPath(myEvent() + ".startDate").value("2031-05-10T20:00"))
                .andExpect(jsonPath(myEvent() + ".endDate").value("2031-05-10T23:00"))
                .andExpect(jsonPath(myEvent() + ".ticketTypes[0].available").value(STOCK));
    }

    @Test
    void draftsAreHidden() throws Exception {
        jdbc.update("update events set status = 'DRAFT' where id = ?", eventId);

        query("{ events { id } }").andExpect(jsonPath(myEvent(), hasSize(0)));
        query("{ event(id: \\\"%d\\\") { id } }".formatted(eventId))
                .andExpect(jsonPath("$.data.event").isEmpty())
                .andExpect(jsonPath("$.errors[0].message").value("Event not found"));
    }

    private String myEvent() {
        return "$.data.events[?(@.id == '" + eventId + "')]";
    }

    private ResultActions query(String query) throws Exception {
        MvcResult started = mockMvc.perform(post("/graphql")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"query\": \"" + query + "\"}")).andReturn();
        return mockMvc.perform(asyncDispatch(started));
    }
}
