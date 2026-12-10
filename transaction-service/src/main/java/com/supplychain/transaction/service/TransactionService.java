package com.supplychain.transaction.service;

import com.supplychain.transaction.api.dto.CreateTransactionRequest;
import com.supplychain.transaction.api.dto.TransactionResponse;
import com.supplychain.transaction.domain.Transaction;
import com.supplychain.transaction.exception.IdempotencyKeyMismatchException;
import com.supplychain.transaction.exception.TransactionNotFoundException;
import com.supplychain.transaction.repository.TransactionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

/**
 * Business logic layer. The controller handles HTTP; this class handles "what does creating a
 * transaction mean". Keeping them apart means the same logic can later be called from a
 * message listener or a batch job without any HTTP involved.
 */
@Service
public class TransactionService {

    private static final Logger log = LoggerFactory.getLogger(TransactionService.class);

    private final TransactionRepository repository;

    // Constructor injection: dependencies are explicit, final, and easy to mock in unit tests.
    public TransactionService(TransactionRepository repository) {
        this.repository = repository;
    }

    /** Result of create(): the transaction, and whether it was newly created (201) or replayed (200). */
    public record CreateResult(TransactionResponse transaction, boolean created) {
    }

    /**
     * Idempotent create.
     *  1. Key seen before  -> replay the original (or 422 if the body differs).
     *  2. Key is new       -> insert.
     *  3. Two requests race with the same new key -> the UNIQUE constraint lets one insert win;
     *     the loser catches the violation, reads the winner's row and replays it.
     *
     * Deliberately NOT @Transactional: in PostgreSQL, once a statement fails inside a transaction,
     * the whole transaction is aborted and the follow-up SELECT in step 3 would fail too.
     * Each repository call runs in its own short transaction instead.
     */
    public CreateResult create(String idempotencyKey, CreateTransactionRequest req) {
        String requestHash = fingerprint(req);

        Optional<Transaction> existing = repository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return replay(existing.get(), idempotencyKey, requestHash);
        }

        try {
            Transaction saved = repository.saveAndFlush(Transaction.received(
                    idempotencyKey, requestHash, req.type(), req.referenceId(), req.sku(), req.quantity(),
                    req.unitPrice(), req.currency(), req.warehouseCode()));
            log.info("Created transaction id={} type={} ref={}", saved.getId(), saved.getType(), saved.getReferenceId());
            return new CreateResult(TransactionResponse.from(saved), true);

        } catch (DataIntegrityViolationException e) {
            // Lost the race to a concurrent request with the same key. If no row exists for this key,
            // the violation was something else (e.g. a CHECK constraint), so rethrow it.
            Transaction winner = repository.findByIdempotencyKey(idempotencyKey).orElseThrow(() -> e);
            log.info("Concurrent duplicate for Idempotency-Key={}, replaying id={}", idempotencyKey, winner.getId());
            return replay(winner, idempotencyKey, requestHash);
        }
    }

    @Transactional(readOnly = true)   // hint to Hibernate/DB: no writes, skip dirty checking
    public TransactionResponse get(UUID id) {
        return repository.findById(id)
                .map(TransactionResponse::from)
                .orElseThrow(() -> new TransactionNotFoundException(id));
    }

    private CreateResult replay(Transaction original, String idempotencyKey, String requestHash) {
        if (!original.matchesRequestHash(requestHash)) {
            throw new IdempotencyKeyMismatchException(idempotencyKey);
        }
        log.info("Idempotent replay for Idempotency-Key={} id={}", idempotencyKey, original.getId());
        return new CreateResult(TransactionResponse.from(original), false);
    }

    /**
     * SHA-256 of the request's business fields in a fixed order. BigDecimal is normalised so that
     * 12.5 and 12.50 count as the same price.
     */
    static String fingerprint(CreateTransactionRequest req) {
        String price = req.unitPrice() == null ? "" : req.unitPrice().stripTrailingZeros().toPlainString();
        String canonical = String.join("|",
                req.type().name(), req.referenceId(), req.sku(), String.valueOf(req.quantity()),
                price, String.valueOf(req.currency()), req.warehouseCode());
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is always available in the JDK", e);
        }
    }
}
