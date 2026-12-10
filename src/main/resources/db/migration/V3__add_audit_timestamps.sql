-- ============================================================================
-- V3__add_audit_timestamps.sql
-- Adds non-destructive created_at timestamps to recipes and reviews for
-- chronological sorting and recent activity tracking.
-- ============================================================================

ALTER TABLE recipes ADD COLUMN created_at TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE reviews ADD COLUMN created_at TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP;
