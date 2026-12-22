package ecommsapp.creditservice.repository;

import ecommsapp.creditservice.entities.TelegramIdentityLink;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TelegramIdentityLinkRepository extends JpaRepository<TelegramIdentityLink, Long> {

    Optional<TelegramIdentityLink> findByTelegramChatId(String telegramChatId);

    Optional<TelegramIdentityLink> findFirstByCustomerIdOrderByLinkedAtDesc(Long customerId);
}
