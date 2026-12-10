-- ============================================================================
-- V1__init_schema.sql
-- Initial RecipeHub schema matching existing JPA entities.
-- Uses IF NOT EXISTS so fresh setups succeed cleanly without disturbing data.
-- ============================================================================

CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL,
    password VARCHAR(255) NOT NULL,
    role VARCHAR(255) NOT NULL,
    CONSTRAINT uk_users_email UNIQUE (email)
);

CREATE TABLE IF NOT EXISTS recipes (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    ingredients TEXT,
    instructions TEXT,
    image_url VARCHAR(1000),
    category VARCHAR(255),
    status VARCHAR(255) NOT NULL DEFAULT 'PENDING',
    user_id BIGINT,
    author_name VARCHAR(255),
    average_rating DOUBLE DEFAULT 0.0
);

CREATE TABLE IF NOT EXISTS reviews (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    rating INT NOT NULL,
    comment TEXT,
    user_id BIGINT NOT NULL,
    recipe_id BIGINT NOT NULL,
    user_name VARCHAR(255)
);

CREATE TABLE IF NOT EXISTS saved_recipes (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    recipe_id BIGINT NOT NULL
);
