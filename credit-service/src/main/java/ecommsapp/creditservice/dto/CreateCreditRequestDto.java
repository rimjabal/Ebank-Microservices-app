package ecommsapp.creditservice.dto;

import jakarta.validation.constraints.Positive;

/** The client is not part of the payload: it is taken from the authenticated token. */
public record CreateCreditRequestDto(
        @Positive double amount,
        @Positive int durationMonths
) {
}
