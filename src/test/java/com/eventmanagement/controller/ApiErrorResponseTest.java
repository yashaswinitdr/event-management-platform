package com.eventmanagement.controller;

import com.eventmanagement.entity.User;
import com.eventmanagement.exception.AccessDeniedException;
import com.eventmanagement.repository.UserRepository;
import com.eventmanagement.security.JwtAuthenticationFilter;
import com.eventmanagement.security.JwtTokenProvider;
import com.eventmanagement.security.SecurityConfig;
import com.eventmanagement.security.UserDetailsServiceImpl;
import com.eventmanagement.service.AuthService;
import com.eventmanagement.service.CurrentUserService;
import com.eventmanagement.service.EventService;
import com.eventmanagement.service.OrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Checks the status code and JSON body a client gets when something goes wrong.
 * The real security filter chain and real JWTs are used, only services and the user table are mocked.
 */
@WebMvcTest(
        controllers = {AuthController.class, EventController.class, OrderController.class},
        properties = {
                "app.jwt.secret=test-only-secret-that-is-at-least-32-bytes",
                "app.jwt.expiration-ms=60000"
        })
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtTokenProvider.class, UserDetailsServiceImpl.class})
class ApiErrorResponseTest {

    private static final String VALID_PURCHASE = "{\"ticketTypeId\": 1, \"quantity\": 1}";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtTokenProvider tokenProvider;

    @MockBean
    private UserRepository userRepository;
    @MockBean
    private AuthService authService;
    @MockBean
    private EventService eventService;
    @MockBean
    private OrderService orderService;
    @MockBean
    private CurrentUserService currentUserService;

    @Test
    void invalidField_returns400AndNamesTheField() throws Exception {
        mockMvc.perform(as(User.Role.ATTENDEE, json(post("/api/orders/purchase"), "{\"ticketTypeId\": 1, \"quantity\": 0}")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors.quantity").exists());
        verifyNoInteractions(orderService);
    }

    @Test
    void malformedJson_returns400() throws Exception {
        mockMvc.perform(json(post("/api/auth/login"), "{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void nonNumericId_returns400() throws Exception {
        mockMvc.perform(get("/api/events/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void missingToken_returns401() throws Exception {
        mockMvc.perform(json(post("/api/orders/purchase"), VALID_PURCHASE))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Authentication required"));
        verifyNoInteractions(orderService);
    }

    @Test
    void invalidToken_returns401() throws Exception {
        mockMvc.perform(json(post("/api/orders/purchase"), VALID_PURCHASE).header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void emptyToken_returns401() throws Exception {
        mockMvc.perform(json(post("/api/orders/purchase"), VALID_PURCHASE).header("Authorization", "Bearer "))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void validTokenOfDeletedUser_returns401() throws Exception {
        MockHttpServletRequestBuilder request = as(User.Role.ATTENDEE, json(post("/api/orders/purchase"), VALID_PURCHASE));
        when(userRepository.findById(7L)).thenReturn(Optional.empty());

        mockMvc.perform(request).andExpect(status().isUnauthorized());
        verifyNoInteractions(orderService);
    }

    @Test
    void wrongPassword_returns401() throws Exception {
        when(authService.authenticateUser(any())).thenThrow(new BadCredentialsException("Bad credentials"));

        mockMvc.perform(json(post("/api/auth/login"), "{\"email\": \"a@example.com\", \"password\": \"wrong\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void organizerBuyingTickets_returns403() throws Exception {
        mockMvc.perform(as(User.Role.ORGANIZER, json(post("/api/orders/purchase"), VALID_PURCHASE)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Access denied"));
        verifyNoInteractions(orderService);
    }

    @Test
    void attendeeDeletingEvent_returns403() throws Exception {
        mockMvc.perform(as(User.Role.ATTENDEE, delete("/api/events/1")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(eventService);
    }

    @Test
    void organizerDeletingSomeoneElsesEvent_returns403() throws Exception {
        doThrow(new AccessDeniedException("Not the event organizer")).when(eventService).deleteEvent(eq(1L), any());

        mockMvc.perform(as(User.Role.ORGANIZER, delete("/api/events/1")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Not the event organizer"));
    }

    @Test
    void unknownPath_returns404() throws Exception {
        mockMvc.perform(as(User.Role.ATTENDEE, get("/api/does-not-exist")))
                .andExpect(status().isNotFound());
    }

    @Test
    void unsupportedMethod_returns405() throws Exception {
        mockMvc.perform(as(User.Role.ORGANIZER, patch("/api/events/1")))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void unexpectedError_returns500WithoutLeakingDetails() throws Exception {
        when(eventService.searchEvents(any())).thenThrow(new IllegalStateException("internal database detail"));

        mockMvc.perform(get("/api/events"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("Unexpected error"))
                .andExpect(content().string(not(containsString("internal database detail"))));
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private MockHttpServletRequestBuilder as(User.Role role, MockHttpServletRequestBuilder request) {
        User user = User.builder().id(7L).email("user@example.com").passwordHash("hash").role(role).build();
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(user));
        return request.header("Authorization", "Bearer " + tokenProvider.generateToken(user));
    }
}
