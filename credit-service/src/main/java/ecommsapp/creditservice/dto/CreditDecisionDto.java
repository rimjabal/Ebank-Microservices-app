package ecommsapp.creditservice.dto;

import ecommsapp.creditservice.model.CreditDecision;
import jakarta.validation.constraints.NotNull;

public record CreditDecisionDto(
        @NotNull CreditDecision decision,
        String motif
) {
}
