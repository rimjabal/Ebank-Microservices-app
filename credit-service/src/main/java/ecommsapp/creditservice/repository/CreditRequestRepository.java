package ecommsapp.creditservice.repository;

import ecommsapp.creditservice.entities.CreditRequest;
import ecommsapp.creditservice.model.CreditStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CreditRequestRepository extends JpaRepository<CreditRequest, Long> {

    Optional<CreditRequest> findByReference(String reference);

    List<CreditRequest> findByCustomerIdOrderByCreatedAtDesc(Long customerId);

    Optional<CreditRequest> findByCustomerIdAndReference(Long customerId, String reference);

    List<CreditRequest> findByCreatedAtBetweenOrderByCreatedAtDesc(LocalDateTime from, LocalDateTime to);

    long countByStatus(CreditStatus status);
}
