package ecommsapp.creditservice.controllers;

import ecommsapp.creditservice.entities.Notification;
import ecommsapp.creditservice.security.CustomerIdentity;
import ecommsapp.creditservice.service.NotificationService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Notifications of the authenticated client (extension "Notifications"). */
@RestController
@RequestMapping("/api/notifications")
@PreAuthorize("hasRole('CLIENT')")
public class NotificationRestController {

    private final NotificationService notificationService;
    private final CustomerIdentity identity;

    public NotificationRestController(NotificationService notificationService, CustomerIdentity identity) {
        this.notificationService = notificationService;
        this.identity = identity;
    }

    @GetMapping("/mine")
    public List<Notification> myNotifications(@AuthenticationPrincipal Jwt jwt) {
        return notificationService.getForCustomer(identity.customerId(jwt));
    }

    @PostMapping("/{id}/read")
    public Notification markAsRead(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return notificationService.markAsRead(identity.customerId(jwt), id);
    }
}
