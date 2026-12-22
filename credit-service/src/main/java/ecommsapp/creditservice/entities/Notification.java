package ecommsapp.creditservice.entities;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Notification shown to a client when an advisor has decided on one of his requests.
 * {@code eventId} is unique: receiving the same event again never creates a second row.
 */
@Entity
@Table(name = "notifications")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String eventId;

    @Column(nullable = false)
    private Long customerId;

    @Column(nullable = false)
    private String reference;

    @Column(nullable = false)
    private String status;

    @Column(nullable = false, length = 1000)
    private String message;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private LocalDateTime readAt;

    /** How many times the event was received (1 = no duplicate). Proof of idempotence for the demo. */
    @Column(nullable = false)
    private int deliveryCount;
}
