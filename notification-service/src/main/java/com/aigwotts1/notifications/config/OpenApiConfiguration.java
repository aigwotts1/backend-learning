package com.aigwotts1.notifications.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(info = @Info(
        title = "Notification Service API", version = "1.0",
        description = "Inspect notifications received from Kafka. Complete a task in the "
                + "Task Tracker API to generate a notification. Records are held in memory "
                + "and are cleared when this service restarts."))
public class OpenApiConfiguration {
}
