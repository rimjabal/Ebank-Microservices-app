package ecommsapp.creditservice.entities;

import ecommsapp.creditservice.model.CreditChannel;
import ecommsapp.creditservice.model.CreditStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "credit_requests")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreditRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String reference;

    @Column(nullable = false)
    private Long customerId;

    @Column(nullable = false)
    private double amount;

    @Column(nullable = false)
    private int durationMonths;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CreditStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CreditChannel channel;

    /** Present only for requests submitted through the Telegram chatbot. */
    private String telegramChatId;

    /** Reason given by the advisor when the request is refused (or an optional note on acceptance). */
    private String decisionReason;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private LocalDateTime decidedAt;

    /** Username of the advisor who took the decision. */
    private String decidedBy;
}
