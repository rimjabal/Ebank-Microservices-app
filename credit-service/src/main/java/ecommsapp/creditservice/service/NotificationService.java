package ecommsapp.creditservice.service;

import ecommsapp.creditservice.entities.Notification;
import ecommsapp.creditservice.events.CreditDecisionEvent;
import ecommsapp.creditservice.repository.NotificationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    /**
     * Idempotent handling of a decision event.
     *
     * @return true when a notification was created, false when the event had already been received
     */
    public synchronized boolean handle(CreditDecisionEvent event) {
        Optional<Notification> existing = notificationRepository.findByEventId(event.eventId());
        if (existing.isPresent()) {
            Notification notification = existing.get();
            notification.setDeliveryCount(notification.getDeliveryCount() + 1);
            notificationRepository.save(notification);
            return false;
        }
        notificationRepository.save(Notification.builder()
                .eventId(event.eventId())
                .customerId(event.customerId())
                .reference(event.reference())
                .status(event.status())
                .message(buildMessage(event))
                .createdAt(LocalDateTime.now())
                .deliveryCount(1)
                .build());
        return true;
    }

    private String buildMessage(CreditDecisionEvent event) {
        String amount = String.format(Locale.FRANCE, "%,.2f", event.amount());
        String base = "Votre demande " + event.reference() + " (" + amount + " sur "
                + event.durationMonths() + " mois) a été ";
        if ("ACCEPTEE".equals(event.status())) {
            return base + "acceptée.";
        }
        String motif = event.motif() == null || event.motif().isBlank() ? "" : " Motif : " + event.motif();
        return base + "refusée." + motif;
    }

    public List<Notification> getForCustomer(Long customerId) {
        return notificationRepository.findByCustomerIdOrderByCreatedAtDesc(customerId);
    }

    public Notification markAsRead(Long customerId, Long notificationId) {
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification introuvable."));
        if (!Objects.equals(notification.getCustomerId(), customerId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Cette notification appartient à un autre client.");
        }
        if (notification.getReadAt() == null) {
            notification.setReadAt(LocalDateTime.now());
            notificationRepository.save(notification);
        }
        return notification;
    }
}
