package com.eventmanagement.contract;

import com.atlassian.oai.validator.OpenApiInteractionValidator;
import com.atlassian.oai.validator.report.LevelResolver;
import com.atlassian.oai.validator.report.ValidationReport;
import com.atlassian.oai.validator.restassured.OpenApiValidationFilter;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;

/**
 * Contract tests: is docs/openapi.json, the API description clients rely on, really what the running app does?
 * Every request and response below is compared with that file: status codes, field names, types and required fields.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ApiContractIT {

    private static final Path CONTRACT = Path.of("docs", "openapi.json");
    private static final ObjectMapper JSON = new ObjectMapper();

    private static final OpenApiValidationFilter CHECK_ALL = filter(LevelResolver.defaultResolver());
    /** For requests that are wrong on purpose. The error response still has to match the contract. */
    private static final OpenApiValidationFilter CHECK_RESPONSE_ONLY = filter(
            LevelResolver.create().withLevel("validation.request", ValidationReport.Level.IGNORE).build());

    @LocalServerPort
    private int port;
    @Autowired
    private JdbcTemplate jdbc;

    private final String run = UUID.randomUUID().toString();
    private final String password = UUID.randomUUID().toString();

    @BeforeEach
    void registerUsers() {
        for (String role : List.of("ORGANIZER", "ATTENDEE")) {
            plain().body(registration(role)).post("/api/auth/register").then().statusCode(201);
        }
    }

    @AfterEach
    void deleteOnlyTheRowsThisTestCreated() {
        String mine = "(select id from users where email like '%' || ? )";
        jdbc.update("delete from tickets where order_id in (select id from orders where user_id in " + mine + ")", emailEnd());
        jdbc.update("delete from orders where user_id in " + mine, emailEnd());
        jdbc.update("delete from users where id in " + mine, emailEnd());
    }

    @Test
    void contractFileMatchesTheCode() throws IOException {
        JsonNode generated = JSON.readTree(plain().get("/v3/api-docs").then().statusCode(200).extract().asString());
        if (Boolean.getBoolean("contract.update")) {
            Files.writeString(CONTRACT, JSON.writerWithDefaultPrettyPrinter().writeValueAsString(generated)
                    .replace("\r\n", "\n") + "\n");
        }
        assertThat(JSON.readTree(CONTRACT.toFile()))
                .as("The API changed. If that is intended, run the tests with -Dcontract.update=true and review the diff of %s", CONTRACT)
                .isEqualTo(generated);
    }

    @TestFactory
    Stream<DynamicTest> protectedEndpointsRejectCallsWithoutToken() throws IOException {
        return operations(true).map(operation -> DynamicTest.dynamicTest(operation.toString(), () ->
                call(operation).then().statusCode(401)));
    }

    @TestFactory
    Stream<DynamicTest> publicEndpointsDoNotAskForAToken() throws IOException {
        return operations(false).map(operation -> DynamicTest.dynamicTest(operation.toString(), () ->
                call(operation).then().statusCode(not(401)).statusCode(not(500))));
    }

    @Test
    void accounts() {
        Map<String, Object> newUser = new HashMap<>(registration("ATTENDEE"));
        newUser.put("email", "second" + emailEnd());
        valid(null).body(newUser).post("/api/auth/register").then().statusCode(201);
        invalid(null).body(registration("ATTENDEE")).post("/api/auth/register").then().statusCode(400);
        // Longer than the database column. This has to be a clear 400, not a database error.
        newUser.put("firstName", "x".repeat(101));
        invalid(null).body(newUser).post("/api/auth/register").then().statusCode(400).body("fieldErrors.firstName", notNullValue());
        invalid(null).body(Map.of("email", "not-an-email")).post("/api/auth/register").then().statusCode(400);
        invalid(null).body(Map.of("email", email("ATTENDEE"), "password", "wrong")).post("/api/auth/login").then().statusCode(401);
        valid(null).body(Map.of("email", email("ATTENDEE"), "password", password)).post("/api/auth/login")
                .then().statusCode(200).body("role", equalTo("ATTENDEE"));
    }

    @Test
    void events() {
        String organizer = token("ORGANIZER");
        int id = createEvent(organizer);

        valid(null).get("/api/events/{id}", id).then().statusCode(200);
        valid(null).queryParam("q", run).queryParam("from", "2030-01-01").get("/api/events")
                .then().statusCode(200).body("totalItems", equalTo(1));
        valid(organizer).body(event("Changed " + run)).put("/api/events/{id}", id).then().statusCode(200);
        valid(organizer).get("/api/organizer/events").then().statusCode(200).body("totalItems", equalTo(1));
        valid(organizer).get("/api/organizer/events/{id}", id).then().statusCode(200);
        valid(token("ATTENDEE")).get("/api/organizer/events/{id}", id).then().statusCode(403);
        invalid(organizer).body(Map.of("title", "")).put("/api/events/{id}", id).then().statusCode(400);
        invalid(token("ATTENDEE")).delete("/api/events/{id}", id).then().statusCode(403);
        valid(organizer).delete("/api/events/{id}", id).then().statusCode(204);
        valid(null).get("/api/events/{id}", id).then().statusCode(404);
        invalid(null).queryParam("size", 1000).get("/api/events").then().statusCode(400);
    }

    @Test
    void orders() {
        String organizer = token("ORGANIZER");
        String attendee = token("ATTENDEE");
        int eventId = createEvent(organizer);
        int ticketTypeId = valid(null).get("/api/events/{id}", eventId).then().extract().path("ticketTypes[0].id");

        int orderId = valid(attendee).body(purchase(ticketTypeId, 2)).post("/api/orders/purchase")
                .then().statusCode(200).extract().path("orderId");
        invalid(attendee).body(purchase(ticketTypeId, 0)).post("/api/orders/purchase").then().statusCode(400);
        valid(attendee).body(purchase(-1, 1)).post("/api/orders/purchase").then().statusCode(404);
        valid(attendee).get("/api/orders").then().statusCode(200).body("totalItems", equalTo(1));
        valid(attendee).get("/api/orders/{id}", orderId).then().statusCode(200);
        valid(organizer).delete("/api/events/{id}", eventId).then().statusCode(409);
        valid(attendee).post("/api/orders/{id}/cancel", orderId).then().statusCode(200);
        valid(attendee).post("/api/orders/{id}/cancel", orderId).then().statusCode(409);
    }

    @Test
    void admin() {
        String admin = token("ATTENDEE");
        valid(admin).get("/api/admin/users").then().statusCode(403);
        createEvent(token("ORGANIZER"));
        jdbc.update("update users set role = 'ADMIN' where email = ?", email("ATTENDEE"));

        valid(admin).get("/api/admin/reports/events").then().statusCode(200);
        valid(admin).queryParam("role", "ORGANIZER").get("/api/admin/users").then().statusCode(200);
    }

    private record Operation(String method, String path) {
        @Override
        public String toString() {
            return method + " " + path;
        }
    }

    /** Reads the endpoints from the contract, so a new endpoint is tested without anyone adding it here. */
    private static Stream<Operation> operations(boolean needsToken) throws IOException {
        JsonNode paths = JSON.readTree(CONTRACT.toFile()).get("paths");
        return StreamSupport.stream(((Iterable<Map.Entry<String, JsonNode>>) paths::fields).spliterator(), false)
                .flatMap(path -> StreamSupport.stream(((Iterable<Map.Entry<String, JsonNode>>) path.getValue()::fields).spliterator(), false)
                        .filter(operation -> needsToken != operation.getValue().has("security"))
                        .map(operation -> new Operation(operation.getKey().toUpperCase(), path.getKey())));
    }

    private io.restassured.response.Response call(Operation operation) {
        RequestSpecification request = invalid(null);
        if (operation.path().contains("{id}")) {
            request.pathParam("id", 1);
        }
        return request.request(operation.method(), operation.path());
    }

    private int createEvent(String organizer) {
        return valid(organizer).body(event("Contract " + run)).post("/api/events").then().statusCode(201).extract().path("id");
    }

    private static Map<String, Object> event(String title) {
        return Map.of("title", title, "location", "Test", "status", "PUBLISHED",
                "startDate", "2030-06-01T18:00:00", "endDate", "2030-06-01T23:00:00",
                "ticketTypes", List.of(Map.of("name", "General", "price", 25.5, "quantity", 10)));
    }

    private static Map<String, Object> purchase(int ticketTypeId, int quantity) {
        return Map.of("ticketTypeId", ticketTypeId, "quantity", quantity);
    }

    private Map<String, Object> registration(String role) {
        return Map.of("email", email(role), "password", password, "firstName", "Contract", "lastName", "Test", "role", role);
    }

    private String token(String role) {
        return plain().body(Map.of("email", email(role), "password", password)).post("/api/auth/login")
                .then().statusCode(200).extract().path("token");
    }

    private String email(String role) {
        return role.toLowerCase() + emailEnd();
    }

    private String emailEnd() {
        return "-" + run + "@example.com";
    }

    private RequestSpecification plain() {
        return given().spec(new RequestSpecBuilder().setPort(port).setContentType(ContentType.JSON).build());
    }

    private RequestSpecification valid(String token) {
        return withToken(plain().filter(CHECK_ALL), token);
    }

    private RequestSpecification invalid(String token) {
        return withToken(plain().filter(CHECK_RESPONSE_ONLY), token);
    }

    private static RequestSpecification withToken(RequestSpecification request, String token) {
        return token == null ? request : request.header("Authorization", "Bearer " + token);
    }

    private static OpenApiValidationFilter filter(LevelResolver levels) {
        return new OpenApiValidationFilter(
                OpenApiInteractionValidator.createForSpecificationUrl(CONTRACT.toString()).withLevelResolver(levels).build());
    }
}
