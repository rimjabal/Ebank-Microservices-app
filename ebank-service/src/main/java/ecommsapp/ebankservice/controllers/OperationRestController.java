package ecommsapp.ebankservice.controllers;

import ecommsapp.ebankservice.dto.OperationRequestDto;
import ecommsapp.ebankservice.entities.AccountOperation;
import ecommsapp.ebankservice.services.OperationService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Banking operations. Access is restricted to advisors in {@code SecurityConfig}. */
@RestController
public class OperationRestController {

    private final OperationService operationService;

    public OperationRestController(OperationService operationService) {
        this.operationService = operationService;
    }

    @PostMapping("/accounts/{id}/operations")
    public AccountOperation recordOperation(@PathVariable String id, @Valid @RequestBody OperationRequestDto dto) {
        return operationService.recordOperation(id, dto.type(), dto.amount());
    }

    @GetMapping("/accounts/{id}/operations")
    public List<AccountOperation> operations(@PathVariable String id) {
        return operationService.getOperations(id);
    }
}
