package ecommsapp.ebankservice.repository;

import ecommsapp.ebankservice.entities.AccountOperation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AccountOperationRepository extends JpaRepository<AccountOperation, Long> {

    List<AccountOperation> findByAccountIdOrderByOperationDateDesc(String accountId);
}
