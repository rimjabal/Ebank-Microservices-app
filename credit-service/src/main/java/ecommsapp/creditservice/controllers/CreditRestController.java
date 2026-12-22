package ecommsapp.creditservice.controllers;

import ecommsapp.creditservice.dto.CreateCreditRequestDto;
import ecommsapp.creditservice.dto.CreditDecisionDto;
import ecommsapp.creditservice.dto.CreditStatsDto;
import ecommsapp.creditservice.dto.TelegramLinkCodeDto;
import ecommsapp.creditservice.dto.TelegramLinkStatusDto;
import ecommsapp.creditservice.entities.CreditRequest;
import ecommsapp.creditservice.entities.TelegramLinkCode;
import ecommsapp.creditservice.security.CustomerIdentity;
import ecommsapp.creditservice.service.CreditService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * Rights are applied on the server:
 * a CLIENT deposits and reads only his own requests, a CONSEILLER reads and processes all of them.
 * The identity of the client always comes from the Keycloak token.
 */
@RestController
@RequestMapping("/api/credits")
public class CreditRestController {

    private final CreditService creditService;
    private final CustomerIdentity identity;

    public CreditRestController(CreditService creditService, CustomerIdentity identity) {
        this.creditService = creditService;
        this.identity = identity;
    }

    // ------------------------------------------------------------------ CLIENT

    /** Deposit from the Angular client space. */
    @PostMapping
    @PreAuthorize("hasRole('CLIENT')")
    public CreditRequest create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateCreditRequestDto dto) {
        return creditService.createRequest(identity.customerId(jwt), dto.amount(), dto.durationMonths());
    }

    /** Requests of the authenticated client, whatever the channel (Angular or Telegram). */
    @GetMapping("/mine")
    @PreAuthorize("hasRole('CLIENT')")
    public List<CreditRequest> myRequests(@AuthenticationPrincipal Jwt jwt) {
        return creditService.getRequestsForCustomer(identity.customerId(jwt));
    }

    @GetMapping("/mine/{reference}")
    @PreAuthorize("hasRole('CLIENT')")
    public CreditRequest myRequest(@AuthenticationPrincipal Jwt jwt, @PathVariable String reference) {
        return creditService.getRequestForCustomer(identity.customerId(jwt), reference);
    }

    /** One-time code to type in Telegram ({@code /link 123456}) to associate the chat with this client. */
    @PostMapping("/telegram-link/code")
    @PreAuthorize("hasRole('CLIENT')")
    public TelegramLinkCodeDto telegramLinkCode(@AuthenticationPrincipal Jwt jwt) {
        TelegramLinkCode code = creditService.createTelegramLinkCode(identity.customerId(jwt));
        return new TelegramLinkCodeDto(code.getCode(), code.getExpiresAt());
    }

    @GetMapping("/telegram-link")
    @PreAuthorize("hasRole('CLIENT')")
    public TelegramLinkStatusDto telegramLinkStatus(@AuthenticationPrincipal Jwt jwt) {
        return creditService.getTelegramLinkStatus(identity.customerId(jwt));
    }

    // ------------------------------------------------------------------ CONSEILLER

    @GetMapping
    @PreAuthorize("hasRole('CONSEILLER')")
    public List<CreditRequest> allRequests() {
        return creditService.getAllRequests();
    }

    @GetMapping("/{reference}")
    @PreAuthorize("hasRole('CONSEILLER')")
    public CreditRequest requestByReference(@PathVariable String reference) {
        return creditService.getByReference(reference);
    }

    @PostMapping("/{reference}/decision")
    @PreAuthorize("hasRole('CONSEILLER')")
    public CreditRequest decide(@AuthenticationPrincipal Jwt jwt, @PathVariable String reference,
                                @Valid @RequestBody CreditDecisionDto dto) {
        return creditService.decide(reference, dto.decision(), dto.motif(), identity.username(jwt));
    }

    /** Demo helper: sends the decision event again to show that duplicates produce one notification. */
    @PostMapping("/{reference}/decision/replay")
    @PreAuthorize("hasRole('CONSEILLER')")
    public CreditRequest replayDecisionEvent(@PathVariable String reference) {
        return creditService.replayDecisionEvent(reference);
    }

    /**
     * Dashboard indicators. {@code from} and {@code to} are deposit dates (yyyy-MM-dd), both
     * inclusive and both optional.
     */
    @GetMapping("/stats")
    @PreAuthorize("hasRole('CONSEILLER')")
    public CreditStatsDto stats(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return creditService.getStats(
                from == null ? null : from.atStartOfDay(),
                to == null ? null : to.plusDays(1).atStartOfDay());
    }
}
