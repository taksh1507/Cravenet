package Cravenet;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Database and email settings. They come from environment variables or, for local
 * use, a .env file in the project folder. Environment variables win.
 * Nothing here has a built-in password, and error messages never contain values.
 */
final class AppConfig {

    static final class ConfigException extends RuntimeException {
        private static final long serialVersionUID = 1L;
        ConfigException(List<String> problems) {
            super("Cravenet is not configured correctly:\n  - " + String.join("\n  - ", problems)
                    + "\nCopy .env.example to .env and fill it in. See SETUP.md.");
        }
    }

    private static final String USERS_DB = "cravenet_database";
    private static final String RESTAURANTS_DB = "restaurantes1_data";
    private static AppConfig instance;

    final String dbHost;
    final int dbPort;
    final String smtpHost;
    final int smtpPort;
    private final String dbUser;
    private final String dbPassword;
    private final String smtpUsername;
    private final String smtpPassword;

    /** Checks every setting and reports all problems together. */
    AppConfig(Map<String, String> env) {
        List<String> problems = new ArrayList<>();
        dbHost = get(env, "CRAVENET_DB_HOST", "localhost");
        if (!dbHost.matches("[A-Za-z0-9._-]+")) {
            problems.add("CRAVENET_DB_HOST must be a host name");
        }
        dbPort = port(env, "CRAVENET_DB_PORT", "3306", problems);
        dbUser = required(env, "CRAVENET_DB_USER", problems);
        dbPassword = required(env, "CRAVENET_DB_PASSWORD", problems);

        smtpHost = get(env, "SMTP_HOST", "smtp.gmail.com");
        smtpPort = port(env, "SMTP_PORT", "587", problems);
        smtpUsername = get(env, "SMTP_USERNAME", "");
        smtpPassword = get(env, "SMTP_PASSWORD", "");
        if (smtpUsername.isEmpty() != smtpPassword.isEmpty()) {
            problems.add("SMTP_USERNAME and SMTP_PASSWORD must be set together");
        } else if (isPlaceholder(smtpUsername) || isPlaceholder(smtpPassword)) {
            problems.add("SMTP_USERNAME or SMTP_PASSWORD still contains a placeholder");
        }
        if (!problems.isEmpty()) {
            throw new ConfigException(problems);
        }
    }

    static synchronized AppConfig get() {
        if (instance == null) {
            instance = new AppConfig(load(System.getenv(), envFile()));
        }
        return instance;
    }

    static Connection connectUsers() throws SQLException {
        return get().connect(USERS_DB);
    }

    static Connection connectRestaurants() throws SQLException {
        return get().connect(RESTAURANTS_DB);
    }

    boolean emailEnabled() {
        return !smtpUsername.isEmpty();
    }

    String smtpUsername() {
        return smtpUsername;
    }

    String smtpPassword() {
        return smtpPassword;
    }

    String jdbcUrl(String database) {
        return "jdbc:mysql://" + dbHost + ":" + dbPort + "/" + database;
    }

    private Connection connect(String database) throws SQLException {
        return DriverManager.getConnection(jdbcUrl(database), dbUser, dbPassword);
    }

    @Override
    public String toString() {
        return "AppConfig[" + dbHost + ":" + dbPort + ", email " + (emailEnabled() ? "on" : "off") + "]";
    }

    /** Values from the file, if there is one, overridden by the environment. */
    static Map<String, String> load(Map<String, String> environment, Path file) {
        Map<String, String> values = new HashMap<>();
        if (file != null && Files.isRegularFile(file)) {
            try {
                for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                    String text = line.trim();
                    int equals = text.indexOf('=');
                    if (!text.startsWith("#") && equals > 0) {
                        values.put(text.substring(0, equals).trim(), unquote(text.substring(equals + 1).trim()));
                    }
                }
            } catch (IOException e) {
                throw new ConfigException(List.of(".env could not be read"));
            }
        }
        values.putAll(environment);
        return values;
    }

    /** The project folder is two levels above the compiled classes in app/bin. */
    private static Path envFile() {
        try {
            URI classes = AppConfig.class.getProtectionDomain().getCodeSource().getLocation().toURI();
            File app = new File(classes).getParentFile();
            return app.toPath().resolveSibling(".env");
        } catch (Exception e) {
            return Path.of(".env");
        }
    }

    private static String unquote(String value) {
        boolean quoted = value.length() > 1
                && (value.startsWith("\"") && value.endsWith("\"") || value.startsWith("'") && value.endsWith("'"));
        return quoted ? value.substring(1, value.length() - 1) : value;
    }

    private static String get(Map<String, String> env, String name, String fallback) {
        String value = env.get(name);
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private static String required(Map<String, String> env, String name, List<String> problems) {
        String value = get(env, name, "");
        if (value.isEmpty()) {
            problems.add(name + " is not set");
        } else if (isPlaceholder(value)) {
            problems.add(name + " still contains a placeholder");
        }
        return value;
    }

    private static int port(Map<String, String> env, String name, String fallback, List<String> problems) {
        String value = get(env, name, fallback);
        if (value.matches("\\d{1,5}") && Integer.parseInt(value) > 0 && Integer.parseInt(value) < 65536) {
            return Integer.parseInt(value);
        }
        problems.add(name + " must be a port number");
        return Integer.parseInt(fallback);
    }

    private static boolean isPlaceholder(String value) {
        String text = value.toLowerCase();
        return text.startsWith("your") || text.contains("change-me") || text.contains("changeme")
                || text.contains("replace-with") || text.contains("example");
    }
}
