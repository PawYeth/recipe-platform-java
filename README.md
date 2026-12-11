# Online Recipe Sharing Platform

A server-rendered Java web application where users can sign up, log in, share recipes with optional photos, rate and comment on approved dishes, manage their profile, and moderate submissions as an administrator. Built with **Java Servlets**, **JDBC**, and **SQLite** using the **DAO pattern** and **Post/Redirect/Get**.

## Features

* **Authentication & accounts:** Sign up with server-side validation, log in/out via POST, and manage profile display name and password.
* **Recipe publishing & discovery:** Submit recipes with optional photo uploads (saved as `PENDING` until approved), browse approved recipes, and search by title or ingredient.
* **Ratings & comments:** Rate approved recipes (1–5 stars, one rating per user per recipe, no self-rating) and post/delete comments (author or admin).
* **Admin moderation:** View status counts and pending recipes, approve or reject submissions with activity logging, and inspect registered users.
* **Responsive UI:** Single-stylesheet mobile-friendly layout (`640px` and `820px` breakpoints) with clean HTML escaping on all user content.

## Tech Stack

| Layer | Technology |
| --- | --- |
| Language | Java 17 |
| Web layer | `javax.servlet` 4.0.1, Filters, server-rendered HTML/CSS |
| Database | SQLite via `sqlite-jdbc` 3.46.1.0 (`PreparedStatement`, DAO pattern) |
| Server | Embedded Jetty 10 (`jetty-maven-plugin` 10.0.24) |
| Build & tests | Maven, JUnit 5 (`junit-jupiter`), Mockito (`mockito-core`) |

## Requirements

* **Java 17** or newer (`java -version`, `javac -version`)
* **Apache Maven 3.8+** (`mvn -v`)
* Internet connection on the first build to download Maven dependencies

## Setup & How to Run

1. Open a terminal in the project root (`recipe-platform-java/`, where `pom.xml` lives).
2. Start the embedded Jetty server:

   ```bash
   mvn jetty:run
   ```

   On Windows, you can also run `run.bat`.
3. Wait until the console prints `Database ready (recipe.db).` and `Started`.
4. Open **http://localhost:8080** in your browser.
5. Press `Ctrl + C` to stop the server.

To build the deployable WAR (`target/recipe-platform.war`):

```bash
mvn clean package
```

`recipe.db` and demo accounts/recipes are created automatically on first startup. To reset the local database, stop the server and delete `recipe.db` (and any files in `uploads/`).

## How to Run Tests

Tests run against isolated temporary SQLite databases and temporary upload directories (via `TestDb`), so they never modify `recipe.db` or `uploads/`:

```bash
mvn test
```

## Demo Accounts

All demo accounts share the password **`password123`**:

| Role | Email | Notes |
| --- | --- | --- |
| `ADMIN` | `admin@recipe.com` | Full moderation & user-list access |
| `USER` | `user1@recipe.com` | Standard member (`Chef Mario`) |
| `USER` | `user2@recipe.com` | Standard member (`Baker Julia`) |

## Roles & Permissions

| Role | Allowed Capabilities |
| --- | --- |
| **Anonymous** | View `/home`, browse/search `/recipes`, view `APPROVED` `/recipe?id=`, view `/uploads/*`, `/login`, `/signup` |
| **`USER`** | All anonymous capabilities plus `/dashboard`, `/recipes/add`, `/profile`, `/recipes/rate` (approved non-own recipes), `/recipes/comment`, `/recipes/comment/delete` (own comments), view own `PENDING`/`REJECTED` recipes, POST `/logout` |
| **`ADMIN`** | All `USER` capabilities plus `/admin`, `/admin/recipes/action` (approve/reject), `/admin/users`, delete any comment, view any recipe status |

Requests to protected user routes redirect anonymous visitors to `/login`; requests to `/admin/*` return `403 Forbidden` for non-admin users.

## Security Measures

* **Password hashing (`PasswordUtil`):** `PBKDF2WithHmacSHA256` with 600,000 iterations and a 16-byte random salt (`pbkdf2_sha256$<iterations>$<saltB64>$<hashB64>`), constant-time verification (`MessageDigest.isEqual`), backward-compatible verification for legacy 20,000-iteration hashes, and transparent re-hashing on login. To run the built-in benchmark: `mvn compile` then `java -cp target/classes com.recipeplatform.util.PasswordUtil`.
* **CSRF protection (`CsrfFilter`):** Per-session 32-byte random token validated on every `POST` request via hidden `_csrf` form field (standard and multipart forms) or `X-CSRF-Token` header; login rotates both the HTTP session and the CSRF token; logout uses `POST`.
* **Role-based access control:** Enforced by `AuthFilter` and `AdminFilter` in `web.xml`, plus ownership/role checks inside servlets (`RecipeDetailServlet`, `RateRecipeServlet`, `DeleteCommentServlet`, `AdminRecipeActionServlet`).
* **Database safety & transactions:** Parameterized `PreparedStatement` queries across all DAOs, `PRAGMA foreign_keys = ON`, `CHECK` constraints, and atomic multi-step writes via `TransactionUtil` (commit on success, automatic rollback on error).
* **XSS & upload hardening:** `HtmlUtil.esc` escapes all dynamic HTML output; `UploadUtil` enforces a 2 MB limit, MIME allow-list (`image/jpeg`, `image/png`, `image/webp`), magic-byte inspection, UUID filenames, and external storage outside the webapp tree; `ImageServlet` blocks path traversal (`..`, `/`, `\`, NUL) and sets `X-Content-Type-Options: nosniff`.

## Project Structure

```text
recipe-platform-java/
  pom.xml
  run.bat
  src/
    main/
      java/com/recipeplatform/
        dao/
          ActivityDao.java
          CommentDao.java / CommentDaoImpl.java
          RatingDao.java / RatingDaoImpl.java
          RecipeDao.java / RecipeDaoImpl.java
          UserDao.java / UserDaoImpl.java
        filter/
          AdminFilter.java
          AuthFilter.java
          CsrfFilter.java
        model/
          Comment.java
          Rating.java
          Recipe.java
          User.java
        servlet/
          AddCommentServlet.java
          AddRecipeServlet.java
          AdminDashboardServlet.java
          AdminRecipeActionServlet.java
          AdminUsersServlet.java
          BaseServlet.java
          DashboardServlet.java
          DeleteCommentServlet.java
          HomeServlet.java
          ImageServlet.java
          LoginServlet.java
          LogoutServlet.java
          ProfileServlet.java
          RateRecipeServlet.java
          RecipeDetailServlet.java
          RecipesServlet.java
          SignupServlet.java
        util/
          DBUtil.java
          DbInitListener.java
          HtmlUtil.java
          PasswordUtil.java
          TransactionUtil.java
          UploadUtil.java
      resources/
        schema.sql
      webapp/
        WEB-INF/web.xml
        css/style.css
        index.html
    test/
      java/com/recipeplatform/
        TestDb.java
        dao/
          CommentDaoImplTest.java
          DatabaseIntegrityTest.java
          RatingDaoImplTest.java
          RecipeDaoImplTest.java
          UserDaoImplTest.java
        filter/
          AdminFilterTest.java
          AuthFilterTest.java
          CsrfFilterTest.java
        servlet/
          AddRecipeServletTest.java
          AdminRecipeActionServletTest.java
          LoginServletTest.java
          SignupServletTest.java
        util/
          HtmlUtilTest.java
          PasswordUtilTest.java
```

## Database Schema Summary

Defined in [schema.sql](src/main/resources/schema.sql) with `FOREIGN KEY ... ON DELETE CASCADE` and `CHECK` constraints:

| Table | Purpose | Key Columns & Constraints |
| --- | --- | --- |
| `users` | Registered accounts | `id`, `name`, `email` (`UNIQUE`), `password_hash`, `role` (`USER` \| `ADMIN`), `created_at` |
| `recipes` | Submitted recipes | `id`, `title`, `ingredients`, `instructions`, `photo_path`, `status` (`PENDING` \| `APPROVED` \| `REJECTED`), `user_id` (FK), `created_at` |
| `ratings` | Star ratings | `id`, `recipe_id` (FK), `user_id` (FK), `stars` (`1..5`), `UNIQUE (recipe_id, user_id)`, `created_at` |
| `comments` | Recipe comments | `id`, `recipe_id` (FK), `user_id` (FK), `content`, `created_at` |
| `user_activity` | Audit/activity log | `id`, `user_id` (FK), `action`, `details`, `created_at` |
| `settings` | Site configuration | `setting_key` (PK), `setting_value` |

## Planned Improvements

* **Site settings enforcement:** Wire the `settings` table (`allow_registrations`) into `SignupServlet` and expose an admin toggle on `/admin`.
* **Recipe editing & deletion:** Allow authors to edit or delete their own recipes (and clean up associated uploaded image files).
* **Admin user management & pagination:** Add role/account management actions on `/admin/users` and pagination for large recipe/moderation lists.
* **Extended test coverage:** Add dedicated unit/integration tests for `UploadUtil` (magic bytes and 2 MB limit), `ImageServlet`, `ProfileServlet`, `RateRecipeServlet`, `AddCommentServlet`, and `DeleteCommentServlet`.
