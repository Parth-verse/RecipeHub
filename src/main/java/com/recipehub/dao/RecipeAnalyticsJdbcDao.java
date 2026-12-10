package com.recipehub.dao;

import com.recipehub.dto.AdminStatsResponse;
import com.recipehub.dto.CategoryStatsResponse;
import com.recipehub.dto.TrendingRecipeResponse;
import com.recipehub.exception.DatabaseOperationException;
import com.recipehub.model.Recipe;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Direct JDBC DAO using parameterized {@link PreparedStatement} queries and try-with-resources.
 * Handles multi-criteria filtered search and multi-table aggregation queries (trending recipes,
 * category stats, and admin platform statistics) alongside Spring Data JPA CRUD repositories.
 */
@Repository
public class RecipeAnalyticsJdbcDao implements RecipeAnalyticsDao {

    private final DataSource dataSource;

    public RecipeAnalyticsJdbcDao(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /**
     * Searches APPROVED recipes using dynamically composed, strictly parameterized SQL.
     * Supports combining keyword (matches title, ingredients, or description), category,
     * minimum rating, and safe allow-listed sorting.
     */
    public List<Recipe> searchApprovedRecipes(String keyword, String category, Double minRating, String sortBy) {
        StringBuilder sql = new StringBuilder(
                "SELECT id, title, description, ingredients, instructions, image_url, " +
                "category, status, user_id, author_name, average_rating " +
                "FROM recipes WHERE status = ?"
        );
        List<Object> params = new ArrayList<>();
        params.add("APPROVED");

        if (keyword != null && !keyword.trim().isEmpty()) {
            sql.append(" AND (LOWER(title) LIKE ? OR LOWER(ingredients) LIKE ? OR LOWER(description) LIKE ?)");
            String likePattern = "%" + keyword.trim().toLowerCase() + "%";
            params.add(likePattern);
            params.add(likePattern);
            params.add(likePattern);
        }

        if (category != null && !category.trim().isEmpty() && !"All".equalsIgnoreCase(category.trim())) {
            sql.append(" AND LOWER(category) = LOWER(?)");
            params.add(category.trim());
        }

        if (minRating != null && minRating > 0.0) {
            sql.append(" AND COALESCE(average_rating, 0.0) >= ?");
            params.add(minRating);
        }

        // Strict allow-list for ORDER BY prevents SQL injection in sort clauses
        String orderClause;
        if ("newest".equalsIgnoreCase(sortBy)) {
            orderClause = " ORDER BY id DESC";
        } else if ("title".equalsIgnoreCase(sortBy)) {
            orderClause = " ORDER BY LOWER(title) ASC, id DESC";
        } else {
            orderClause = " ORDER BY COALESCE(average_rating, 0.0) DESC, id DESC";
        }
        sql.append(orderClause);

        List<Recipe> results = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            for (int i = 0; i < params.size(); i++) {
                Object value = params.get(i);
                if (value instanceof Double) {
                    ps.setDouble(i + 1, (Double) value);
                } else {
                    ps.setString(i + 1, value.toString());
                }
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    results.add(mapRecipeRow(rs));
                }
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to execute recipe search query", e);
        }
        return results;
    }

    /**
     * Returns top trending APPROVED recipes ranked by weighted popularity score
     * combining average rating, review count, and bookmark count.
     */
    public List<TrendingRecipeResponse> findTrendingRecipes(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 24));
        String sql =
                "SELECT r.id, r.title, r.description, r.image_url, r.category, r.author_name, " +
                "       COALESCE(r.average_rating, 0.0) AS average_rating, " +
                "       COALESCE(rev.review_count, 0) AS review_count, " +
                "       COALESCE(sr.saved_count, 0) AS saved_count, " +
                "       (COALESCE(r.average_rating, 0.0) * 2.0 + COALESCE(rev.review_count, 0) * 1.5 + COALESCE(sr.saved_count, 0) * 1.0) AS popularity_score " +
                "FROM recipes r " +
                "LEFT JOIN (SELECT recipe_id, COUNT(*) AS review_count FROM reviews GROUP BY recipe_id) rev ON rev.recipe_id = r.id " +
                "LEFT JOIN (SELECT recipe_id, COUNT(*) AS saved_count FROM saved_recipes GROUP BY recipe_id) sr ON sr.recipe_id = r.id " +
                "WHERE r.status = ? " +
                "ORDER BY popularity_score DESC, average_rating DESC, r.id DESC " +
                "LIMIT ?";

        List<TrendingRecipeResponse> trending = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, "APPROVED");
            ps.setInt(2, safeLimit);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    double score = Math.round(rs.getDouble("popularity_score") * 10.0) / 10.0;
                    trending.add(new TrendingRecipeResponse(
                            rs.getLong("id"),
                            rs.getString("title"),
                            rs.getString("description"),
                            rs.getString("image_url"),
                            rs.getString("category"),
                            rs.getString("author_name"),
                            rs.getDouble("average_rating"),
                            rs.getLong("review_count"),
                            rs.getLong("saved_count"),
                            score
                    ));
                }
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to fetch trending recipes", e);
        }
        return trending;
    }

    /**
     * Returns approved recipe counts and average ratings grouped by category.
     */
    public List<CategoryStatsResponse> getCategoryStatistics() {
        String sql =
                "SELECT category, COUNT(*) AS recipe_count, " +
                "       COALESCE(ROUND(AVG(COALESCE(average_rating, 0.0)), 1), 0.0) AS avg_rating " +
                "FROM recipes " +
                "WHERE status = ? AND category IS NOT NULL AND category <> '' " +
                "GROUP BY category " +
                "ORDER BY recipe_count DESC, category ASC";

        List<CategoryStatsResponse> stats = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, "APPROVED");

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    stats.add(new CategoryStatsResponse(
                            rs.getString("category"),
                            rs.getLong("recipe_count"),
                            rs.getDouble("avg_rating")
                    ));
                }
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to fetch category statistics", e);
        }
        return stats;
    }

    /**
     * Computes platform-wide summary metrics for the Admin dashboard using PreparedStatements.
     */
    public AdminStatsResponse getPlatformStatistics() {
        AdminStatsResponse stats = new AdminStatsResponse();

        String userRoleSql = "SELECT UPPER(role) AS role_name, COUNT(*) AS cnt FROM users GROUP BY UPPER(role)";
        String recipeStatusSql = "SELECT UPPER(status) AS status_name, COUNT(*) AS cnt FROM recipes GROUP BY UPPER(status)";
        String avgRatingSql = "SELECT COALESCE(ROUND(AVG(average_rating), 1), 0.0) AS avg_rating FROM recipes WHERE status = ? AND average_rating > 0";
        String reviewCountSql = "SELECT COUNT(*) AS cnt FROM reviews";
        String savedCountSql = "SELECT COUNT(*) AS cnt FROM saved_recipes";

        try (Connection conn = dataSource.getConnection()) {
            // 1. User counts by role
            try (PreparedStatement ps = conn.prepareStatement(userRoleSql);
                 ResultSet rs = ps.executeQuery()) {
                long totalUsers = 0;
                while (rs.next()) {
                    String role = rs.getString("role_name");
                    long count = rs.getLong("cnt");
                    totalUsers += count;
                    if ("ADMIN".equals(role)) {
                        stats.setAdminCount(count);
                    } else if ("CONTRIBUTOR".equals(role)) {
                        stats.setContributorCount(count);
                    } else if ("EXPLORER".equals(role)) {
                        stats.setExplorerCount(count);
                    }
                }
                stats.setTotalUsers(totalUsers);
            }

            // 2. Recipe counts by moderation status
            try (PreparedStatement ps = conn.prepareStatement(recipeStatusSql);
                 ResultSet rs = ps.executeQuery()) {
                long totalRecipes = 0;
                while (rs.next()) {
                    String status = rs.getString("status_name");
                    long count = rs.getLong("cnt");
                    totalRecipes += count;
                    if ("APPROVED".equals(status)) {
                        stats.setApprovedRecipes(count);
                    } else if ("PENDING".equals(status)) {
                        stats.setPendingRecipes(count);
                    } else if ("REJECTED".equals(status)) {
                        stats.setRejectedRecipes(count);
                    }
                }
                stats.setTotalRecipes(totalRecipes);
            }

            // 3. Average platform rating for approved, rated recipes
            try (PreparedStatement ps = conn.prepareStatement(avgRatingSql)) {
                ps.setString(1, "APPROVED");
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        stats.setAveragePlatformRating(rs.getDouble("avg_rating"));
                    }
                }
            }

            // 4. Total reviews
            try (PreparedStatement ps = conn.prepareStatement(reviewCountSql);
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    stats.setTotalReviews(rs.getLong("cnt"));
                }
            }

            // 5. Total saved recipes
            try (PreparedStatement ps = conn.prepareStatement(savedCountSql);
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    stats.setTotalSavedRecipes(rs.getLong("cnt"));
                }
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to fetch platform statistics", e);
        }

        return stats;
    }

    private Recipe mapRecipeRow(ResultSet rs) throws SQLException {
        Recipe recipe = new Recipe();
        recipe.setId(rs.getLong("id"));
        recipe.setTitle(rs.getString("title"));
        recipe.setDescription(rs.getString("description"));
        recipe.setIngredients(rs.getString("ingredients"));
        recipe.setInstructions(rs.getString("instructions"));
        recipe.setImageUrl(rs.getString("image_url"));
        recipe.setCategory(rs.getString("category"));
        recipe.setStatus(rs.getString("status"));
        long userId = rs.getLong("user_id");
        recipe.setUserId(rs.wasNull() ? null : userId);
        recipe.setAuthorName(rs.getString("author_name"));
        double avg = rs.getDouble("average_rating");
        recipe.setAverageRating(rs.wasNull() ? 0.0 : avg);
        return recipe;
    }
}
