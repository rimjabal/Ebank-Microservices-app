package ecommsapp.ebankservice.services;

import ecommsapp.ebankservice.entities.AccountOperation;
import ecommsapp.ebankservice.entities.BankAccount;
import ecommsapp.ebankservice.events.OperationEventPublisher;
import ecommsapp.ebankservice.model.OperationType;
import ecommsapp.ebankservice.repository.AccountOperationRepository;
import ecommsapp.ebankservice.repository.BankAccountRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class OperationService {

    private final BankAccountRepository accountRepository;
    private final AccountOperationRepository operationRepository;
    private final OperationEventPublisher eventPublisher;

    public OperationService(BankAccountRepository accountRepository,
                            AccountOperationRepository operationRepository,
                            OperationEventPublisher eventPublisher) {
        this.accountRepository = accountRepository;
        this.operationRepository = operationRepository;
        this.eventPublisher = eventPublisher;
    }

    /** Records a debit or a credit, updates the balance, then publishes the event to Kafka. */
    public AccountOperation recordOperation(String accountId, OperationType type, double amount) {
        if (amount <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le montant doit être positif.");
        }
        BankAccount account = accountRepository.findById(accountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Compte introuvable."));
        if (type == OperationType.DEBIT && account.getBalance() < amount) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Solde insuffisant.");
        }

        account.setBalance(type == OperationType.DEBIT
                ? account.getBalance() - amount
                : account.getBalance() + amount);
        accountRepository.save(account);

        AccountOperation operation = operationRepository.save(AccountOperation.builder()
                .accountId(accountId)
                .type(type)
                .amount(amount)
                .operationDate(LocalDateTime.now())
                .build());

        eventPublisher.publish(operation);
        return operation;
    }

    public List<AccountOperation> getOperations(String accountId) {
        return operationRepository.findByAccountIdOrderByOperationDateDesc(accountId);
    }
}
