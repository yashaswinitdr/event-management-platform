package com.eventmanagement.config;

import com.eventmanagement.dto.response.ErrorResponse;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.servers.Server;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Describes the API for Swagger UI and adds the Authorize button, where you paste the token from the login response. */
@Configuration
@OpenAPIDefinition(
        info = @Info(title = "Event Ticketing API", version = "1.0",
                description = "Log in with POST /api/auth/login, copy the token, click Authorize and paste it."),
        servers = @Server(url = "/"),
        security = @SecurityRequirement(name = "jwt"))
@SecurityScheme(name = "jwt", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class OpenApiConfig {

    static {
        // The API sends dates like 2027-06-01T18:00:00. The default "date-time" format would promise a time zone.
        SpringDocUtils.getConfig().replaceWithSchema(LocalDateTime.class, new StringSchema()
                .pattern("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}(:\\d{2}(\\.\\d+)?)?$")
                .description("Date and time without a time zone")
                .example("2027-06-01T18:00:00"));
    }

    /**
     * Adds what springdoc cannot see in the controllers: the errors that Spring Security, validation and
     * GlobalExceptionHandler produce, and the fact that responses always contain all of their fields.
     */
    @Bean
    public OpenApiCustomizer documentErrorsAndRequiredFields() {
        return api -> {
            api.getComponents().getSchemas().forEach((name, schema) -> {
                if (name.endsWith("Response")) {
                    schema.setRequired(new ArrayList<>(schema.getProperties().keySet()));
                }
            });
            ModelConverters.getInstance().read(ErrorResponse.class).forEach((name, schema) -> {
                schema.setRequired(List.of("message", "timestamp"));
                api.getComponents().addSchemas(name, schema);
            });

            api.getPaths().forEach((path, item) -> item.readOperations().forEach(operation -> {
                boolean isPublic = operation.getSecurity() != null && operation.getSecurity().isEmpty();
                if (operation.getRequestBody() != null || operation.getParameters() != null) {
                    addError(operation, "400", "Invalid input");
                }
                if (!isPublic) {
                    addError(operation, "401", "Token is missing or invalid");
                    addError(operation, "403", "Wrong role, or not the owner");
                }
                if (path.contains("{id}")) {
                    addError(operation, "404", "Not found");
                }
                addError(operation, "500", "Unexpected error");
            }));
        };
    }

    private static void addError(Operation operation, String status, String description) {
        if (!operation.getResponses().containsKey(status)) {
            Schema<?> error = new Schema<>().$ref("#/components/schemas/ErrorResponse");
            operation.getResponses().addApiResponse(status, new ApiResponse().description(description)
                    .content(new Content().addMediaType("application/json", new MediaType().schema(error))));
        }
    }
}
