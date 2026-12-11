package com.recipeplatform.util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.servlet.ServletContextEvent;
import javax.servlet.ServletContextListener;

/**
 * Runs once when the web application starts: creates the tables from schema.sql
 * and, on an empty database, inserts demo accounts and sample recipes inside a single transaction.
 */
public class DbInitListener implements ServletContextListener {

    @Override
    public void contextInitialized(ServletContextEvent event) {
        try {
            try (Connection c = DBUtil.getConnection()) {
                createTables(c);
            }
            TransactionUtil.run(this::seedIfEmpty);
            System.out.println("Database ready (recipe.db).");
        } catch (SQLException | IOException e) {
            throw new IllegalStateException("Could not initialise the database", e);
        }
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        // nothing to clean up: connections are closed after every query
    }

    /** Reads schema.sql from the classpath and runs each parsed SQL statement. */
    public static void createTables(Connection c) throws SQLException, IOException {
        try (InputStream in = DbInitListener.class.getResourceAsStream("/schema.sql")) {
            if (in == null) {
                throw new IOException("schema.sql was not found in src/main/resources");
            }
            String script = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            List<String> statements = splitSqlStatements(script);
            try (Statement st = c.createStatement()) {
                for (String statement : statements) {
                    st.execute(statement);
                }
            }
        }
    }

    /**
     * Splits a multi-statement SQL script into individual statements without breaking on
     * semicolons inside comments, quoted strings, quoted identifiers, or trigger bodies.
     *
     * @param script raw SQL script text (may be {@code null})
     * @return list of non-empty SQL statements ready to execute
     */
    public static List<String> splitSqlStatements(String script) {
        List<String> statements = new ArrayList<>();
        if (script == null || script.isBlank()) {
            return statements;
        }

        StringBuilder current = new StringBuilder();
        String firstWord = null;
        String secondWord = null;
        String thirdWord = null;
        boolean isTrigger = false;
        int blockDepth = 0;

        int n = script.length();
        int i = 0;
        while (i < n) {
            char ch = script.charAt(i);
            char next = (i + 1 < n) ? script.charAt(i + 1) : '\0';

            // Single-line comment: -- ... until newline
            if (ch == '-' && next == '-') {
                i += 2;
                while (i < n && script.charAt(i) != '\n') {
                    i++;
                }
                if (i < n) {
                    current.append('\n');
                    i++;
                }
                continue;
            }

            // Block comment: /* ... */
            if (ch == '/' && next == '*') {
                i += 2;
                while (i < n) {
                    if (script.charAt(i) == '*' && i + 1 < n && script.charAt(i + 1) == '/') {
                        i += 2;
                        break;
                    }
                    i++;
                }
                current.append(' ');
                continue;
            }

            // Single-quoted string literal ('...' with '' escapes)
            if (ch == '\'') {
                i = readQuoted(script, i, '\'', current);
                continue;
            }

            // Double-quoted identifier ("..." with "" escapes)
            if (ch == '"') {
                i = readQuoted(script, i, '"', current);
                continue;
            }

            // Backtick-quoted identifier (`...` with `` escapes)
            if (ch == '`') {
                i = readQuoted(script, i, '`', current);
                continue;
            }

            // Bracket-quoted identifier ([...])
            if (ch == '[') {
                current.append(ch);
                i++;
                while (i < n) {
                    char c = script.charAt(i);
                    current.append(c);
                    i++;
                    if (c == ']') {
                        break;
                    }
                }
                continue;
            }

            // Word token: track CREATE [TEMP|TEMPORARY] TRIGGER and BEGIN/CASE/END depth
            if (isWordStart(ch)) {
                int start = i;
                i++;
                while (i < n && isWordPart(script.charAt(i))) {
                    i++;
                }
                String word = script.substring(start, i);
                current.append(word);

                String upper = word.toUpperCase(Locale.ROOT);
                if (firstWord == null) {
                    firstWord = upper;
                } else if (secondWord == null) {
                    secondWord = upper;
                    isTrigger = "CREATE".equals(firstWord) && "TRIGGER".equals(secondWord);
                } else if (thirdWord == null) {
                    thirdWord = upper;
                    if (!isTrigger) {
                        isTrigger = "CREATE".equals(firstWord)
                                && ("TEMP".equals(secondWord) || "TEMPORARY".equals(secondWord))
                                && "TRIGGER".equals(thirdWord);
                    }
                }

                if (isTrigger) {
                    if ("BEGIN".equals(upper) || "CASE".equals(upper)) {
                        blockDepth++;
                    } else if ("END".equals(upper) && blockDepth > 0) {
                        blockDepth--;
                    }
                }
                continue;
            }

            // Statement terminator outside comments, quotes, and trigger bodies
            if (ch == ';' && blockDepth == 0) {
                String stmt = current.toString().trim();
                if (!stmt.isEmpty()) {
                    statements.add(stmt);
                }
                current.setLength(0);
                firstWord = null;
                secondWord = null;
                thirdWord = null;
                isTrigger = false;
                i++;
                continue;
            }

            current.append(ch);
            i++;
        }

        String trailing = current.toString().trim();
        if (!trailing.isEmpty()) {
            statements.add(trailing);
        }
        return statements;
    }

    private static int readQuoted(String script, int start, char quote, StringBuilder out) {
        int n = script.length();
        out.append(quote);
        int i = start + 1;
        while (i < n) {
            char c = script.charAt(i);
            out.append(c);
            i++;
            if (c == quote) {
                if (i < n && script.charAt(i) == quote) {
                    out.append(quote);
                    i++;
                } else {
                    break;
                }
            }
        }
        return i;
    }

    private static boolean isWordStart(char ch) {
        return (ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z') || ch == '_';
    }

    private static boolean isWordPart(char ch) {
        return isWordStart(ch) || (ch >= '0' && ch <= '9');
    }

    /** Adds demo data only when there are no users yet (runs inside a single transaction). */
    private void seedIfEmpty(Connection c) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM users");
             ResultSet rs = ps.executeQuery()) {
            if (rs.next() && rs.getInt(1) > 0) {
                return;
            }
        }

        int admin = insertUser(c, "Admin", "admin@recipe.com", "ADMIN");
        int user1 = insertUser(c, "Chef Mario", "user1@recipe.com", "USER");
        int user2 = insertUser(c, "Baker Julia", "user2@recipe.com", "USER");

        int pizza = insertRecipe(c, "Classic Margherita Pizza",
                "Pizza dough\nTomato sauce\nFresh mozzarella\nBasil leaves\nOlive oil\nSalt",
                "Preheat the oven to 250C.\nStretch the dough and spread the sauce.\n"
                        + "Add the mozzarella and bake for 10 minutes.\nTop with basil and olive oil.",
                "APPROVED", user1);
        int pasta = insertRecipe(c, "Creamy Mushroom Pasta",
                "Penne pasta\nMushrooms\nGarlic\nCream\nParmesan\nBlack pepper",
                "Boil the pasta until tender.\nFry the mushrooms and garlic in butter.\n"
                        + "Add the cream and parmesan, then toss with the pasta.",
                "APPROVED", user2);
        int paneer = insertRecipe(c, "Paneer Butter Masala",
                "Paneer cubes\nTomato puree\nButter\nCream\nGaram masala\nKasuri methi",
                "Simmer the tomato puree with butter and spices.\nAdd the cream and paneer.\n"
                        + "Cook for 5 minutes and finish with kasuri methi.",
                "APPROVED", user1);
        insertRecipe(c, "Masala Chai",
                "Water\nMilk\nTea leaves\nGinger\nCardamom\nSugar",
                "Boil the water with ginger and cardamom.\nAdd the tea leaves and milk.\nSimmer, sweeten and strain.",
                "APPROVED", user2);
        insertRecipe(c, "Chocolate Lava Cake",
                "Dark chocolate\nButter\nEggs\nSugar\nFlour",
                "Melt the chocolate with butter.\nWhisk in the eggs, sugar and flour.\nBake for 12 minutes.",
                "PENDING", user1);

        insertRating(c, pizza, user2, 5);
        insertRating(c, pizza, admin, 4);
        insertRating(c, pasta, user1, 4);
        insertRating(c, paneer, user2, 5);
        insertRating(c, paneer, admin, 5);

        String settingsSql = "INSERT OR IGNORE INTO settings (setting_key, setting_value) VALUES (?, ?)";
        try (PreparedStatement ps = c.prepareStatement(settingsSql)) {
            ps.setString(1, "allow_registrations");
            ps.setString(2, "true");
            ps.executeUpdate();
        }
        System.out.println("Demo data added: admin@recipe.com, user1@recipe.com, user2@recipe.com (password123)");
    }

    private int insertUser(Connection c, String name, String email, String role) throws SQLException {
        String sql = "INSERT INTO users (name, email, password_hash, role) VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, name);
            ps.setString(2, email);
            ps.setString(3, PasswordUtil.hash("password123"));
            ps.setString(4, role);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getInt(1);
            }
        }
    }

    private int insertRecipe(Connection c, String title, String ingredients, String instructions,
                             String status, int userId) throws SQLException {
        String sql = "INSERT INTO recipes (title, ingredients, instructions, status, user_id) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, title);
            ps.setString(2, ingredients);
            ps.setString(3, instructions);
            ps.setString(4, status);
            ps.setInt(5, userId);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getInt(1);
            }
        }
    }

    private void insertRating(Connection c, int recipeId, int userId, int stars) throws SQLException {
        String sql = "INSERT INTO ratings (recipe_id, user_id, stars) VALUES (?, ?, ?)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, recipeId);
            ps.setInt(2, userId);
            ps.setInt(3, stars);
            ps.executeUpdate();
        }
    }
}
