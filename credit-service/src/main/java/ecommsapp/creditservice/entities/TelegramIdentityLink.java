package ecommsapp.creditservice.entities;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Links a Telegram chat id to a verified E-Bank customer id.
 * Created from an authenticated Angular session (Keycloak OIDC will provide the identity).
 */
@Entity
@Table(name = "telegram_identity_links")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TelegramIdentityLink {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String telegramChatId;

    @Column(nullable = false)
    private Long customerId;

    @Column(nullable = false)
    private LocalDateTime linkedAt;
}
