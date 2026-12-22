package ecommsapp.creditservice.repository;

import ecommsapp.creditservice.entities.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    Optional<Notification> findByEventId(String eventId);

    List<Notification> findByCustomerIdOrderByCreatedAtDesc(Long customerId);
}
