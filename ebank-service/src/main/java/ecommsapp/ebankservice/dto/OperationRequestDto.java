package ecommsapp.ebankservice.dto;

import ecommsapp.ebankservice.model.OperationType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record OperationRequestDto(
        @NotNull OperationType type,
        @Positive double amount
) {
}
