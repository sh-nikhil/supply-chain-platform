package com.supplychain.transaction.api;

import com.supplychain.transaction.api.dto.CreateTransactionRequest;
import com.supplychain.transaction.api.dto.TransactionResponse;
import com.supplychain.transaction.service.TransactionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.UUID;

/**
 * HTTP layer only: map URLs to methods, read headers/body, pick status codes.
 * No business logic here; that lives in TransactionService.
 */
@RestController                                // @Controller + every method's return value is written as JSON
@RequestMapping("/api/v1/transactions")        // "v1" lets us ship a breaking v2 later without breaking clients
public class TransactionController {

    private final TransactionService service;

    public TransactionController(TransactionService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<TransactionResponse> create(
            @RequestHeader("Idempotency-Key") String idempotencyKey,   // missing header -> 400
            @Valid @RequestBody CreateTransactionRequest request) {    // @Valid triggers all the validation rules

        if (idempotencyKey.isBlank() || idempotencyKey.length() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Idempotency-Key must be 1-100 characters");
        }

        TransactionService.CreateResult result = service.create(idempotencyKey, request);
        TransactionResponse body = result.transaction();

        if (!result.created()) {
            // Retry of a request we already processed: same answer, nothing new created.
            return ResponseEntity.ok().header("Idempotent-Replayed", "true").body(body);
        }

        // 201 Created + Location header pointing at the new resource (REST convention)
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(body.id()).toUri();
        return ResponseEntity.created(location).body(body);
    }

    @GetMapping("/{id}")
    public TransactionResponse get(@PathVariable UUID id) {   // non-UUID id -> 400 automatically
        return service.get(id);                                  // returning an object -> 200 OK + JSON
    }
}
