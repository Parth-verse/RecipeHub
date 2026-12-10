-- ============================================================================
-- V2__add_indexes_and_constraints.sql
-- Performance indexes for recipe browsing, moderation queue, reviews, and bookmarks.
-- Non-destructive migration: preserves all existing rows.
-- ============================================================================

CREATE INDEX idx_recipes_status ON recipes (status);
CREATE INDEX idx_recipes_category ON recipes (category);
CREATE INDEX idx_recipes_user_id ON recipes (user_id);

CREATE INDEX idx_reviews_recipe_id ON reviews (recipe_id);
CREATE INDEX idx_reviews_user_recipe ON reviews (user_id, recipe_id);

CREATE INDEX idx_saved_recipes_user_id ON saved_recipes (user_id);
CREATE INDEX idx_saved_recipes_recipe_id ON saved_recipes (recipe_id);
