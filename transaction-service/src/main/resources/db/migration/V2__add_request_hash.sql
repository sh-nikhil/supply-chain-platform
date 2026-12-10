-- V2: store a SHA-256 fingerprint of the original request body, so a retried request with the
-- same Idempotency-Key can be told apart from a *different* request that reuses the key.
--
-- Nullable on purpose: rows created before V2 have no hash. In production the safe pattern is
-- "expand -> backfill -> contract": add nullable, backfill old rows, then add NOT NULL in a later migration.
ALTER TABLE transactions ADD COLUMN request_hash CHAR(64);
