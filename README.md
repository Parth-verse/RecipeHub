# RecipeHub

RecipeHub is a full-stack Java Spring Boot web application for discovering, creating, moderating, saving, rating, and reviewing culinary recipes.

---

## Project Overview

RecipeHub enforces strict role-based access control across three user roles (**ADMIN**, **CONTRIBUTOR**, and **EXPLORER**), session-based Spring Security authentication with CSRF protection, Flyway versioned MySQL schema migrations, Spring Data JPA for core ORM persistence, and direct JDBC `PreparedStatement` queries for parameterized multi-criteria search, trending discovery, and admin dashboard analytics.

---

## Technology Stack

### Backend
- **Java 17+** (compiled with `--release 17`)
- **Spring Boot 3.3.4** (`spring-boot-starter-web`, `spring-boot-starter-security`, `spring-boot-starter-data-jpa`, `spring-boot-starter-jdbc`)
- **Maven**
- **Flyway** (`flyway-core`, `flyway-mysql`)
- **MySQL 8** (`mysql-connector-j`)

### Frontend
- **HTML5**, **CSS3**, **Vanilla JavaScript (Fetch API)** with CSRF (`X-XSRF-TOKEN`) support and responsive layout

### Testing
- **JUnit 5**, **Mockito**, **Spring Boot Test**, **Spring Security Test (`MockMvc`)**, **H2 In-Memory Database** (MySQL compatibility mode, test scope only)

---

## Features

- **User Authentication & Session Security**:
  - Public registration for `EXPLORER` and `CONTRIBUTOR` accounts (public `ADMIN` registration is strictly blocked on the backend).
  - BCrypt password hashing (`BCryptPasswordEncoder`).
  - Session-based authentication with session fixation protection (`changeSessionId`), concurrent session limit, HttpOnly/SameSite session cookies, and secure logout invalidation.
  - CSRF protection enabled via `CookieCsrfTokenRepository` (`XSRF-TOKEN` cookie + `X-XSRF-TOKEN` header).
- **Recipe Discovery & Trending**:
  - Trending & Most Popular section ranked by weighted rating, review count, and bookmark count (`GET /api/recipes/trending`).
  - Multi-criteria search across title, ingredients, and description combined with category filter, minimum rating filter, and sorting (`rating`, `newest`, `title`).
- **Contributor Workflow**:
  - Create, edit, and delete personal recipes; newly submitted or edited recipes enter `PENDING` status for moderation.
  - Resource ownership enforcement so contributors cannot modify or delete another user's recipes.
- **Explorer Workflow**:
  - Browse approved recipes, bookmark/remove saved recipes, submit 1–5 star ratings and comments (duplicate reviews prevented per user), and delete own reviews.
- **Administrator Dashboard & Moderation**:
  - Platform statistics overview (users by role, recipes by status, total reviews, total bookmarks, average platform rating) via `GET /api/admin/stats`.
  - Review pending recipe queue and approve or reject submissions (`PUT /api/admin/recipes/{id}/approve` and `/reject`).

---

## Available Roles and Permissions

| Role | Self-Registration | Permissions |
| --- | --- | --- |
| **ADMIN** | Blocked (provisioned via env vars or DBA) | Access admin dashboard & platform stats, view pending queue, approve/reject recipes, edit/delete any recipe or review, plus Explorer/Contributor capabilities |
| **CONTRIBUTOR** | Allowed | Create recipes (starts `PENDING`), view `My Recipes`, edit/delete own recipes, plus browse, search, review, and save recipes |
| **EXPLORER** | Allowed (default) | Browse & search approved recipes, view recipe details, save/unsave recipes, submit & delete own reviews |
| **Public (Unauthenticated)** | — | View home, approved recipe catalog, trending recipes, approved recipe details, and public reviews |

---

## Architecture

RecipeHub follows a clean layered architecture:

```text
Browser (HTML / CSS / JS + X-XSRF-TOKEN)
   │
   ▼
Spring Security Filter Chain (CSRF, Session Auth, RBAC URL & @PreAuthorize)
   │
   ▼
REST Controllers (/api/auth, /api/recipes, /api/admin, /api/saved-recipes, /api/reviews)
   │
   ▼
Service Layer (Business Logic, Validation, Ownership Checks, @Transactional)
   │
   ├──► Spring Data JPA Repositories (Users, Recipes, Reviews, SavedRecipes CRUD)
   └──► Direct JDBC DAO (PreparedStatement + try-with-resources for Search & Analytics)
   │
   ▼
MySQL 8 Database (Schema managed by Flyway Migrations V1–V3)
```

### Package Structure

```text
src/main/java/com/recipehub/
├── config/       # SecurityConfig, CsrfCookieFilter, UserDetails, SecurityUtils, DataLoader
├── controller/   # AuthController, RecipeController, AdminController, ReviewController, SavedRecipeController
├── dao/          # RecipeAnalyticsDao & RecipeAnalyticsJdbcDao (PreparedStatement queries)
├── dto/          # Request/Response DTOs
├── exception/    # Custom exceptions & GlobalExceptionHandler (@RestControllerAdvice)
├── model/        # JPA Entities (User, Recipe, Review, SavedRecipe)
├── repository/   # Spring Data JPA Repositories
└── service/      # Business & transaction logic (UserService, RecipeService, ReviewService, SavedRecipeService)
```

---

## Database Configuration & Flyway Migrations

Schema changes are managed by Flyway under `src/main/resources/db/migration/`:

- `V1__init_schema.sql`: Creates `users`, `recipes`, `reviews`, and `saved_recipes` tables.
- `V2__add_indexes_and_constraints.sql`: Adds lookup indexes on status, category, user IDs, and recipe IDs without altering existing rows.
- `V3__add_audit_timestamps.sql`: Adds non-destructive `created_at` timestamp columns to `recipes` and `reviews`.

`spring.flyway.baseline-on-migrate=true` and `spring.jpa.hibernate.ddl-auto=validate` ensure existing MySQL databases are preserved and schema mappings are verified on startup.

---

## Setup Instructions

### Prerequisites
- Java 17 or newer
- Maven 3.9+
- MySQL 8.0+

### 1. Clone the Repository

```bash
git clone https://github.com/Parth-verse/RecipeHub.git
cd RecipeHub
```

### 2. Configure Environment Variables

Copy `.env.example` for reference (never commit `.env` or real passwords). Set the required environment variables in your shell before running:

#### Windows PowerShell
```powershell
$env:MYSQL_HOST="localhost"
$env:MYSQL_PORT="3306"
$env:MYSQL_DATABASE="recipehub"
$env:MYSQL_USERNAME="root"
$env:MYSQL_PASSWORD="YOUR_MYSQL_PASSWORD"

# Required only on initial startup if no ADMIN account exists in the database:
$env:ADMIN_EMAIL="admin@recipehub.com"
$env:ADMIN_PASSWORD="YOUR_STRONG_ADMIN_PASSWORD"
```

#### Linux / macOS
```bash
export MYSQL_HOST=localhost
export MYSQL_PORT=3306
export MYSQL_DATABASE=recipehub
export MYSQL_USERNAME=root
export MYSQL_PASSWORD="YOUR_MYSQL_PASSWORD"
export ADMIN_EMAIL="admin@recipehub.com"
export ADMIN_PASSWORD="YOUR_STRONG_ADMIN_PASSWORD"
```

Optional seed variables for local development (`SEED_CONTRIBUTOR_EMAIL`, `SEED_CONTRIBUTOR_PASSWORD`, `SEED_EXPLORER_EMAIL`, `SEED_EXPLORER_PASSWORD`) are documented in `.env.example`.

---

## Running Instructions

Start the Spring Boot application with Maven:

```bash
mvn spring-boot:run
```

Once started, open:

```text
http://localhost:8085
```

---

## Testing Instructions

Automated tests run against an isolated H2 in-memory database (`test` profile) with Flyway migrations and Hibernate schema validation enabled.

Run all unit, JDBC `PreparedStatement`, and `MockMvc` security integration tests:

```bash
mvn test
```

### Test Coverage Summary
- **Unit Tests (`UserServiceTest`, `RecipeServiceTest`, `ReviewServiceTest`, `SavedRecipeServiceTest`)**: Password hashing, public ADMIN registration blocking, ownership checks, review rating recalculation, duplicate prevention, and bookmark validation.
- **JDBC DAO Tests (`RecipeAnalyticsJdbcDaoTest`)**: Parameterized multi-criteria search, SQL injection resilience, trending score aggregation, category breakdown, and admin statistics.
- **Security & API Integration Tests (`SecurityAndApiIntegrationTest`)**: Login + session ID rotation (session fixation protection), invalid login handling, CSRF enforcement, logout session invalidation, role-based URL & method authorization (`ADMIN`, `CONTRIBUTOR`, `EXPLORER`, anonymous), and end-to-end recipe/moderation/review/bookmark flows.



---

## Future Improvements

- Add pagination for recipe listings.
- Introduce nutrition information for recipes.
- Improve the user interface and mobile responsiveness.
- Expand recipe discovery and filtering options.
- Enhance automated testing and application performance.

