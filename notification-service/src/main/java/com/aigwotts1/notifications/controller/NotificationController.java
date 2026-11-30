package com.aigwotts1.notifications.controller;

import com.aigwotts1.notifications.dto.Notification;
import com.aigwotts1.notifications.service.NotificationService;
import java.util.List;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Notifications", description = "Inspect notifications consumed from Kafka")
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
    private final NotificationService service;

    public NotificationController(NotificationService service) {
        this.service = service;
    }

    // Notifications now arrive from Kafka. HTTP remains for inspecting the result.
    @Operation(summary = "List recorded notifications", description = "Complete a task in Task Tracker, then execute this request again. Delivery is asynchronous. Records are cleared on service restart.")
    @GetMapping
    public List<Notification> list() {
        return service.findAll();
    }
}
