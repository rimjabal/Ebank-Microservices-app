package ecommsapp.creditservice;

import ecommsapp.creditservice.entities.CreditRequest;
import ecommsapp.creditservice.entities.TelegramIdentityLink;
import ecommsapp.creditservice.model.CreditChannel;
import ecommsapp.creditservice.model.CreditDecision;
import ecommsapp.creditservice.model.CreditStatus;
import ecommsapp.creditservice.repository.CreditRequestRepository;
import ecommsapp.creditservice.events.CreditDecisionEvent;
import ecommsapp.creditservice.events.DecisionEventPublisher;
import ecommsapp.creditservice.repository.TelegramIdentityLinkRepository;
import ecommsapp.creditservice.repository.TelegramLinkCodeRepository;
import ecommsapp.creditservice.service.CreditService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CreditServiceTest {

    @Mock
    private CreditRequestRepository creditRequestRepository;

    @Mock
    private TelegramIdentityLinkRepository telegramIdentityLinkRepository;

    @Mock
    private TelegramLinkCodeRepository telegramLinkCodeRepository;

    @Mock
    private DecisionEventPublisher decisionEventPublisher;

    @InjectMocks
    private CreditService creditService;

    @Test
    void telegramDepositCreatesPendingRequestWithReference() {
        when(telegramIdentityLinkRepository.findByTelegramChatId("12345"))
                .thenReturn(Optional.of(TelegramIdentityLink.builder()
                        .telegramChatId("12345").customerId(1L).build()));
        when(creditRequestRepository.save(any(CreditRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        CreditRequest request = creditService.submitCreditRequest("12345", 15000, 24);

        assertNotNull(request.getReference());
        assertTrue(request.getReference().startsWith("CRD-"));
        assertEquals(CreditStatus.EN_ATTENTE, request.getStatus());
        assertEquals(CreditChannel.TELEGRAM, request.getChannel());
        assertEquals(1L, request.getCustomerId());
        assertEquals("12345", request.getTelegramChatId());
        assertNotNull(request.getCreatedAt());
        assertNull(request.getDecidedAt());
    }

    @Test
    void unlinkedTelegramChatCannotSubmit() {
        when(telegramIdentityLinkRepository.findByTelegramChatId("unknown"))
                .thenReturn(Optional.empty());

        assertThrows(ResponseStatusException.class,
                () -> creditService.submitCreditRequest("unknown", 15000, 24));
        verify(creditRequestRepository, never()).save(any());
    }

    @Test
    void processedRequestKeepsItsDecision() {
        CreditRequest request = CreditRequest.builder().reference("CRD-2026-TEST")
                .status(CreditStatus.EN_ATTENTE).build();
        when(creditRequestRepository.findByReference("CRD-2026-TEST")).thenReturn(Optional.of(request));
        when(creditRequestRepository.save(any(CreditRequest.class))).thenReturn(request);

        CreditRequest decided = creditService.decide("CRD-2026-TEST", CreditDecision.ACCEPTEE, null);

        assertEquals(CreditStatus.ACCEPTEE, decided.getStatus());
        assertNotNull(decided.getDecidedAt());
        assertThrows(ResponseStatusException.class,
                () -> creditService.decide("CRD-2026-TEST", CreditDecision.REFUSEE, "trop cher"));
        assertEquals(CreditStatus.ACCEPTEE, request.getStatus(), "decision must remain final");
        verify(decisionEventPublisher, times(1)).publish(any(CreditDecisionEvent.class));
    }

    @Test
    void refusalRequiresReason() {
        CreditRequest request = CreditRequest.builder().reference("CRD-2026-TEST2")
                .status(CreditStatus.EN_ATTENTE).build();
        when(creditRequestRepository.findByReference("CRD-2026-TEST2")).thenReturn(Optional.of(request));

        assertThrows(ResponseStatusException.class,
                () -> creditService.decide("CRD-2026-TEST2", CreditDecision.REFUSEE, "  "));
        assertEquals(CreditStatus.EN_ATTENTE, request.getStatus());
    }
}
