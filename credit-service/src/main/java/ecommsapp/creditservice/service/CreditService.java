package ecommsapp.creditservice.service;

import ecommsapp.creditservice.dto.CreditStatsDto;
import ecommsapp.creditservice.dto.TelegramLinkStatusDto;
import ecommsapp.creditservice.entities.CreditRequest;
import ecommsapp.creditservice.entities.TelegramIdentityLink;
import ecommsapp.creditservice.entities.TelegramLinkCode;
import ecommsapp.creditservice.events.CreditDecisionEvent;
import ecommsapp.creditservice.events.DecisionEventPublisher;
import ecommsapp.creditservice.model.CreditChannel;
import ecommsapp.creditservice.model.CreditDecision;
import ecommsapp.creditservice.model.CreditStatus;
import ecommsapp.creditservice.repository.CreditRequestRepository;
import ecommsapp.creditservice.repository.TelegramIdentityLinkRepository;
import ecommsapp.creditservice.repository.TelegramLinkCodeRepository;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
public class CreditService {

    private static final double MILLIS_PER_DAY = 86_400_000d;
    private static final int LINK_CODE_VALIDITY_MINUTES = 10;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final CreditRequestRepository creditRequestRepository;
    private final TelegramIdentityLinkRepository telegramIdentityLinkRepository;
    private final TelegramLinkCodeRepository telegramLinkCodeRepository;
    private final DecisionEventPublisher decisionEventPublisher;

    public CreditService(CreditRequestRepository creditRequestRepository,
                         TelegramIdentityLinkRepository telegramIdentityLinkRepository,
                         TelegramLinkCodeRepository telegramLinkCodeRepository,
                         DecisionEventPublisher decisionEventPublisher) {
        this.creditRequestRepository = creditRequestRepository;
        this.telegramIdentityLinkRepository = telegramIdentityLinkRepository;
        this.telegramLinkCodeRepository = telegramLinkCodeRepository;
        this.decisionEventPublisher = decisionEventPublisher;
    }

    // ------------------------------------------------------------------ deposits

    /**
     * Deposit a credit request submitted from the Angular SPA.
     * {@code customerId} comes from the Keycloak token of the caller, never from the payload.
     */
    public CreditRequest createRequest(Long customerId, double amount, int durationMonths) {
        return createRequest(customerId, amount, durationMonths, CreditChannel.ANGULAR, null);
    }

    /**
     * MCP tool used by the Telegram chatbot. The chatbot only knows the chat id: the server resolves
     * the E-Bank identity from the link created in an authenticated Angular session, so a request can
     * never be submitted on behalf of an arbitrary customer.
     */
    @McpTool(name = "submitCreditRequest",
            description = "Submit a credit request for the client linked to this Telegram chat. "
                    + "Returns the request reference and its status EN_ATTENTE. "
                    + "Call this tool only after the client has explicitly confirmed the amount and duration.")
    public CreditRequest submitCreditRequest(
            @McpToolParam(description = "Telegram chat id of the client") String telegramChatId,
            @McpToolParam(description = "Requested amount, strictly positive") double amount,
            @McpToolParam(description = "Repayment duration in months, strictly positive") int durationMonths) {

        TelegramIdentityLink link = telegramIdentityLinkRepository.findByTelegramChatId(telegramChatId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Compte Telegram non associé : veuillez lier votre chat depuis l'espace client Angular."));
        return createRequest(link.getCustomerId(), amount, durationMonths,
                CreditChannel.TELEGRAM, telegramChatId);
    }

    private CreditRequest createRequest(Long customerId, double amount, int durationMonths,
                                        CreditChannel channel, String telegramChatId) {
        if (amount <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le montant doit être positif.");
        }
        if (durationMonths <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La durée doit être positive.");
        }

        CreditRequest request = CreditRequest.builder()
                .reference(generateReference())
                .customerId(customerId)
                .amount(amount)
                .durationMonths(durationMonths)
                .status(CreditStatus.EN_ATTENTE)
                .channel(channel)
                .telegramChatId(telegramChatId)
                .createdAt(LocalDateTime.now())
                .build();
        return creditRequestRepository.save(request);
    }

    private String generateReference() {
        return "CRD-" + LocalDateTime.now().getYear() + "-"
                + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
    }

    // ------------------------------------------------------------------ client space

    public List<CreditRequest> getRequestsForCustomer(Long customerId) {
        return creditRequestRepository.findByCustomerIdOrderByCreatedAtDesc(customerId);
    }

    /** A client may only read his own requests: another client's reference is answered with 403. */
    public CreditRequest getRequestForCustomer(Long customerId, String reference) {
        CreditRequest request = getByReference(reference);
        if (!Objects.equals(request.getCustomerId(), customerId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Cette demande appartient à un autre client.");
        }
        return request;
    }

    // ------------------------------------------------------------------ advisor space

    public CreditRequest getByReference(String reference) {
        return creditRequestRepository.findByReference(reference)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Demande introuvable."));
    }

    public List<CreditRequest> getAllRequests() {
        return creditRequestRepository.findAll().stream()
                .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .toList();
    }

    public CreditRequest decide(String reference, CreditDecision decision, String motif) {
        return decide(reference, decision, motif, null);
    }

    /** The decision is final: a processed request keeps its decision forever. */
    public CreditRequest decide(String reference, CreditDecision decision, String motif, String advisor) {
        CreditRequest request = getByReference(reference);

        if (request.getStatus() != CreditStatus.EN_ATTENTE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Demande déjà traitée : la décision est définitive.");
        }
        if (decision == CreditDecision.REFUSEE && (motif == null || motif.isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Un motif est obligatoire pour refuser une demande.");
        }

        request.setStatus(decision == CreditDecision.ACCEPTEE ? CreditStatus.ACCEPTEE : CreditStatus.REFUSEE);
        request.setDecisionReason(motif == null || motif.isBlank() ? null : motif.trim());
        request.setDecidedAt(LocalDateTime.now());
        request.setDecidedBy(advisor);
        CreditRequest saved = creditRequestRepository.save(request);

        decisionEventPublisher.publish(toEvent(request));
        return saved;
    }

    /**
     * Publishes the decision event of an already processed request a second time.
     * Used in the demonstration to show that a duplicated event yields a single notification.
     */
    public CreditRequest replayDecisionEvent(String reference) {
        CreditRequest request = getByReference(reference);
        if (request.getStatus() == CreditStatus.EN_ATTENTE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Aucune décision à republier : la demande est encore en attente.");
        }
        decisionEventPublisher.publish(toEvent(request));
        return request;
    }

    private CreditDecisionEvent toEvent(CreditRequest request) {
        return new CreditDecisionEvent(
                "DECISION-" + request.getReference(),
                request.getReference(),
                request.getCustomerId(),
                request.getStatus().name(),
                request.getDecisionReason(),
                request.getAmount(),
                request.getDurationMonths(),
                String.valueOf(request.getDecidedAt()));
    }

    /**
     * Indicators of the advisor dashboard. The period applies to the deposit date; either bound
     * may be omitted. {@code to} is exclusive.
     */
    public CreditStatsDto getStats(LocalDateTime from, LocalDateTime to) {
        List<CreditRequest> requests = creditRequestRepository.findAll().stream()
                .filter(r -> from == null || !r.getCreatedAt().isBefore(from))
                .filter(r -> to == null || r.getCreatedAt().isBefore(to))
                .toList();

        double averageMillis = requests.stream()
                .filter(r -> r.getDecidedAt() != null)
                .mapToLong(r -> Duration.between(r.getCreatedAt(), r.getDecidedAt()).toMillis())
                .average()
                .orElse(0d);

        return new CreditStatsDto(
                requests.stream().filter(r -> r.getStatus() == CreditStatus.EN_ATTENTE).count(),
                requests.stream().filter(r -> r.getStatus() == CreditStatus.ACCEPTEE).count(),
                requests.stream().filter(r -> r.getStatus() == CreditStatus.REFUSEE).count(),
                requests.size(),
                averageMillis / MILLIS_PER_DAY,
                averageMillis / 1000d);
    }

    // ------------------------------------------------------------------ Telegram identity link

    /** Step 1, from the authenticated Angular session: a short-lived one-time code for this client. */
    public TelegramLinkCode createTelegramLinkCode(Long customerId) {
        TelegramLinkCode code = TelegramLinkCode.builder()
                .code(String.format("%06d", RANDOM.nextInt(1_000_000)))
                .customerId(customerId)
                .expiresAt(LocalDateTime.now().plusMinutes(LINK_CODE_VALIDITY_MINUTES))
                .used(false)
                .build();
        return telegramLinkCodeRepository.save(code);
    }

    /**
     * Step 2, from the Telegram chat: the chatbot forwards the code typed by the client.
     * A valid code proves that the person in this chat owns the authenticated Angular session.
     */
    @McpTool(name = "linkTelegramAccount",
            description = "Link a Telegram chat to an E-Bank client using the one-time code "
                    + "displayed in the client's authenticated Angular session.")
    public TelegramIdentityLink linkTelegramAccount(
            @McpToolParam(description = "Telegram chat id of the client") String telegramChatId,
            @McpToolParam(description = "One-time code shown in the Angular client space") String code) {

        TelegramLinkCode linkCode = telegramLinkCodeRepository
                .findFirstByCodeAndUsedFalseOrderByExpiresAtDesc(code == null ? "" : code.trim())
                .filter(c -> c.getExpiresAt().isAfter(LocalDateTime.now()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Code de liaison invalide ou expiré : générez un nouveau code depuis l'espace client Angular."));
        linkCode.setUsed(true);
        telegramLinkCodeRepository.save(linkCode);
        return linkTelegramIdentity(telegramChatId, linkCode.getCustomerId());
    }

    /** Stores the link between a Telegram chat id and a verified customer. */
    public TelegramIdentityLink linkTelegramIdentity(String telegramChatId, Long customerId) {
        TelegramIdentityLink link = telegramIdentityLinkRepository.findByTelegramChatId(telegramChatId)
                .orElseGet(() -> TelegramIdentityLink.builder().telegramChatId(telegramChatId).build());
        link.setCustomerId(customerId);
        link.setLinkedAt(LocalDateTime.now());
        return telegramIdentityLinkRepository.save(link);
    }

    public TelegramLinkStatusDto getTelegramLinkStatus(Long customerId) {
        return telegramIdentityLinkRepository.findFirstByCustomerIdOrderByLinkedAtDesc(customerId)
                .map(link -> new TelegramLinkStatusDto(true, link.getTelegramChatId(), link.getLinkedAt()))
                .orElseGet(() -> new TelegramLinkStatusDto(false, null, null));
    }
}
