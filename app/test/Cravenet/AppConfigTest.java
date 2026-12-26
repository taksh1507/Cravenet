package Cravenet;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AppConfigTest {

    private static Map<String, String> valid(String... changes) {
        Map<String, String> env = new HashMap<>(Map.of("CRAVENET_DB_USER", "app", "CRAVENET_DB_PASSWORD", "p4ss-for-tests"));
        for (int i = 0; i < changes.length; i += 2) {
            env.put(changes[i], changes[i + 1]);
        }
        return env;
    }

    private static String problems(Map<String, String> env) {
        return assertThrows(AppConfig.ConfigException.class, () -> new AppConfig(env)).getMessage();
    }

    @Test
    void validSettingsLoadWithDefaults() {
        AppConfig config = new AppConfig(valid());
        assertEquals("jdbc:mysql://localhost:3306/cravenet_database", config.jdbcUrl("cravenet_database"));
        assertFalse(config.emailEnabled());
    }

    @Test
    void userAndPasswordHaveNoFallbackAndAreReportedTogether() {
        String message = problems(Map.of());
        assertTrue(message.contains("CRAVENET_DB_USER is not set"));
        assertTrue(message.contains("CRAVENET_DB_PASSWORD is not set"));
    }

    @Test
    void badValuesAreRefused() {
        assertTrue(problems(valid("CRAVENET_DB_PASSWORD", "your-password")).contains("placeholder"));
        assertTrue(problems(valid("CRAVENET_DB_PORT", "99999")).contains("CRAVENET_DB_PORT"));
        assertTrue(problems(valid("CRAVENET_DB_HOST", "db/x?allowLoadLocalInfile=true")).contains("CRAVENET_DB_HOST"));
        assertTrue(problems(valid("SMTP_USERNAME", "a@b.co")).contains("must be set together"));
    }

    @Test
    void messagesNeverContainValues() {
        String secret = "s3cret-value";
        assertFalse(problems(valid("CRAVENET_DB_PASSWORD", secret, "CRAVENET_DB_PORT", "x")).contains(secret));
        assertFalse(new AppConfig(valid("CRAVENET_DB_PASSWORD", secret)).toString().contains(secret));
    }

    @Test
    void envFileIsReadAndTheEnvironmentWins(@TempDir Path dir) throws Exception {
        Path file = Files.writeString(dir.resolve(".env"),
                "# comment\nCRAVENET_DB_USER = file-user\nCRAVENET_DB_PASSWORD=\"a=b#c\"\nCRAVENET_DB_PORT=3307\n");
        Map<String, String> values = AppConfig.load(Map.of("CRAVENET_DB_USER", "real-user"), file);
        assertEquals("real-user", values.get("CRAVENET_DB_USER"));
        assertEquals("a=b#c", values.get("CRAVENET_DB_PASSWORD"));
        assertEquals(3307, new AppConfig(values).dbPort);
        assertTrue(AppConfig.load(Map.of(), dir.resolve("missing")).isEmpty());
    }

    @Test
    void exampleFileListsEverySettingAndIsRefusedUntilFilledIn() {
        Map<String, String> example = AppConfig.load(Map.of(), Path.of(".env.example"));
        assertEquals(8, example.size());
        problems(example);
        example.putAll(valid());
        assertEquals(3306, new AppConfig(example).dbPort);
    }

    /** Only AppConfig may open connections, and no file may hold a literal password. */
    @Test
    void sourceContainsNoCredentials() throws Exception {
        Pattern literal = Pattern.compile("(?i)(password|passwd|pwd)\\w*\\s*=\\s*\"[^\"]+\"|getConnection\\([^)]*\"[^\"]*\"\\s*\\)");
        try (Stream<Path> files = Files.walk(Path.of("app/src"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).collect(Collectors.toList())) {
                String source = Files.readString(file);
                assertFalse(literal.matcher(source).find(), "Literal credential in " + file);
                if (!file.endsWith("AppConfig.java")) {
                    assertEquals(List.of(), Stream.of("DriverManager", "jdbc:mysql").filter(source::contains).collect(Collectors.toList()), file.toString());
                }
            }
        }
    }
}
