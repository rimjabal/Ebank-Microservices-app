package ecommsapp.ebankservice.entities;

import ecommsapp.ebankservice.model.OperationType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** A debit or a credit recorded on a bank account. */
@Entity
@Table(name = "account_operations")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class AccountOperation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String accountId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OperationType type;

    @Column(nullable = false)
    private double amount;

    @Column(nullable = false)
    private LocalDateTime operationDate;
}
