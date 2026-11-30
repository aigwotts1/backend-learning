package com.aigwotts1.tasktracker.common.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(info = @Info(
        title = "Task Tracker API", version = "1.0",
        description = "Create, list, fetch, update, complete and delete tasks. "
                + "Completing a task publishes a Kafka event after the task is committed; "
                + "the notification may become visible shortly afterward."))
public class OpenApiConfiguration {
}
