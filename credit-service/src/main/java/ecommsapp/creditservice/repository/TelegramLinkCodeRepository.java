package ecommsapp.creditservice.repository;

import ecommsapp.creditservice.entities.TelegramLinkCode;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TelegramLinkCodeRepository extends JpaRepository<TelegramLinkCode, Long> {

    Optional<TelegramLinkCode> findFirstByCodeAndUsedFalseOrderByExpiresAtDesc(String code);
}
