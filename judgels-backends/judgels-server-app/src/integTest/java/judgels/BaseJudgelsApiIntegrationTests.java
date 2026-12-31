package judgels;

import static jakarta.ws.rs.core.MediaType.MULTIPART_FORM_DATA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.awaitility.Awaitility.await;
import static org.hibernate.cfg.AvailableSettings.DIALECT;
import static org.hibernate.cfg.AvailableSettings.GENERATE_STATISTICS;
import static org.hibernate.cfg.AvailableSettings.HBM2DDL_AUTO;

import com.google.common.io.MoreFiles;
import com.google.common.io.RecursiveDeleteOption;
import feign.form.FormData;
import io.dropwizard.core.server.DefaultServerFactory;
import io.dropwizard.db.DataSourceFactory;
import io.dropwizard.jetty.HttpConnectorFactory;
import io.dropwizard.testing.DropwizardTestSupport;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import judgels.api.catalog.lesson.Lesson;
import judgels.api.catalog.lesson.LessonCreateData;
import judgels.api.catalog.problem.Problem;
import judgels.api.catalog.problem.ProblemCreateData;
import judgels.api.catalog.problem.ProblemStatement;
import judgels.api.catalog.problem.bundle.EssayItemConfig;
import judgels.api.catalog.problem.bundle.ItemConfig;
import judgels.api.catalog.problem.bundle.ItemType;
import judgels.api.catalog.problem.bundle.MultipleChoiceItemConfig;
import judgels.api.catalog.problem.bundle.ShortAnswerItemConfig;
import judgels.api.catalog.problem.bundle.item.ProblemItemCreateData;
import judgels.api.catalog.problem.bundle.item.ProblemItemUpdateData;
import judgels.api.catalog.problem.editorial.ProblemEditorialCreateData;
import judgels.api.catalog.problem.version.ProblemVersionCommitData;
import judgels.api.session.Credentials;
import judgels.api.session.Session;
import judgels.api.user.User;
import judgels.api.user.UserData;
import judgels.api.user.role.UserRole;
import judgels.api.user.role.UserRolesAddData;
import judgels.api.user.role.UserRolesRemoveData;
import judgels.client.LessonClient;
import judgels.client.ProblemClient;
import judgels.client.ProblemEditorialClient;
import judgels.client.ProblemItemClient;
import judgels.client.ProblemStatementClient;
import judgels.client.ProblemVersionClient;
import judgels.client.SessionClient;
import judgels.client.UserClient;
import judgels.client.UserRoleClient;
import judgels.core.feign.FeignClients;
import judgels.core.mailer.MailerConfiguration;
import judgels.core.messaging.RabbitMQConfiguration;
import judgels.grading.JudgelsServerGradingConfiguration;
import judgels.rating.RatingConfiguration;
import judgels.training.TrainingConfiguration;
import judgels.training.stats.StatsConfiguration;
import judgels.user.superadmin.SuperadminConfiguration;
import org.assertj.core.api.AbstractThrowableAssert;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.h2.Driver;
import org.hibernate.dialect.H2Dialect;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ExtensionContext.Namespace;
import org.junit.jupiter.api.extension.ExtensionContext.Store;

@ExtendWith(BaseJudgelsApiIntegrationTests.JudgelsAppExtension.class)
public abstract class BaseJudgelsApiIntegrationTests {
    private static final String DB_URL = "jdbc:h2:mem:test";

    protected static final String ADMIN = "admin";
    protected static final String USER = "user";
    protected static final String GUEST = "guest";

    private static JudgelsApp app;
    private static final Map<String, String> TOKENS_BY_USERNAME = new HashMap<>();

    protected static User admin;
    protected static User user;

    protected static String superadminToken;
    protected static String adminToken;
    protected static String userToken;

    @BeforeAll
    static void setUpUsers() {
        TOKENS_BY_USERNAME.clear();
        TOKENS_BY_USERNAME.put(GUEST, "");

        Session superadminSession = createClient(SessionClient.class).logIn(Credentials.of("superadmin", "superadmin"));
        superadminToken = superadminSession.getToken();
        TOKENS_BY_USERNAME.put("superadmin", superadminToken);

        admin = createUser(ADMIN);
        adminToken = getToken(admin);
        grantRoles(
                admin,
                UserRole.SYSTEM_ADMIN,
                UserRole.PROBLEM_ADMIN,
                UserRole.CONTEST_ADMIN,
                UserRole.TRAINING_ADMIN);

        user = createUser(USER);
        userToken = getToken(user);
    }

    static class JudgelsAppExtension implements BeforeAllCallback {
        @Override
        public void beforeAll(ExtensionContext context) throws Exception {
            Store store = context.getRoot().getStore(Namespace.GLOBAL);
            JudgelsApp existingApp = store.get(JudgelsApp.class, JudgelsApp.class);
            if (existingApp == null) {
                app = JudgelsApp.start();
                store.put(JudgelsApp.class, app);
            } else {
                app = existingApp;
                app.reset();
            }
        }
    }

    private static class JudgelsApp implements Store.CloseableResource {
        private final DropwizardTestSupport<JudgelsServerApplicationConfiguration> support;
        private final Path baseDataDir;
        private final Path baseDataSnapshotDir;
        private final List<String> dbSnapshot;

        private JudgelsApp(
                DropwizardTestSupport<JudgelsServerApplicationConfiguration> support,
                Path baseDataDir,
                Path baseDataSnapshotDir,
                List<String> dbSnapshot) {

            this.support = support;
            this.baseDataDir = baseDataDir;
            this.baseDataSnapshotDir = baseDataSnapshotDir;
            this.dbSnapshot = dbSnapshot;
        }

        static JudgelsApp start() throws Exception {
            Path baseDataDir = Files.createTempDirectory("judgels");
            DropwizardTestSupport<JudgelsServerApplicationConfiguration> support = createSupport(baseDataDir);

            // An in-memory database is gone once its last connection is closed, so keep one open until the app has its
            // own.
            try (Connection connection = DriverManager.getConnection(DB_URL)) {
                createMySqlFunctions();
                support.before();
            }

            Path baseDataSnapshotDir = Files.createTempDirectory("judgels-snapshot");
            copyDirectoryContents(baseDataDir, baseDataSnapshotDir);

            return new JudgelsApp(support, baseDataDir, baseDataSnapshotDir, snapshotDb());
        }

        int getLocalPort() {
            return support.getLocalPort();
        }

        void reset() throws Exception {
            restoreDb(dbSnapshot);
            MoreFiles.deleteDirectoryContents(baseDataDir, RecursiveDeleteOption.ALLOW_INSECURE);
            copyDirectoryContents(baseDataSnapshotDir, baseDataDir);
        }

        @Override
        public void close() throws IOException {
            support.after();
            MoreFiles.deleteRecursively(baseDataDir, RecursiveDeleteOption.ALLOW_INSECURE);
            MoreFiles.deleteRecursively(baseDataSnapshotDir, RecursiveDeleteOption.ALLOW_INSECURE);
        }

        // These functions are built into MySQL, but not into H2.
        private static void createMySqlFunctions() {
            executeSql("CREATE ALIAS UNIX_TIMESTAMP FOR \"judgels.persistence.h2.H2SqlFunctions.unixTimestamp\"");
            executeSql("CREATE ALIAS FROM_UNIXTIME FOR \"judgels.persistence.h2.H2SqlFunctions.fromUnixTime\"");
        }

        /** Returns the statements that insert the rows the app starts with. */
        private static List<String> snapshotDb() throws SQLException {
            return queryDb("SCRIPT NOPASSWORDS NOSETTINGS").stream()
                    .filter(sql -> sql.startsWith("INSERT INTO"))
                    .toList();
        }

        // Restores only the rows. Recreating the tables would need to lock the schema, which the background jobs of the
        // app, still running at this point, may be holding.
        private static void restoreDb(List<String> snapshot) throws SQLException {
            for (String table : queryDb(
                    "SELECT TABLE_NAME FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA = 'PUBLIC'")) {
                executeSql("DELETE FROM \"" + table + "\"");
            }
            for (String sql : snapshot) {
                executeSql(sql);
            }
        }

        private static List<String> queryDb(String sql) throws SQLException {
            List<String> rows = new ArrayList<>();
            try (Connection connection = DriverManager.getConnection(DB_URL);
                    Statement statement = connection.createStatement();
                    ResultSet resultSet = statement.executeQuery(sql)) {
                while (resultSet.next()) {
                    rows.add(resultSet.getString(1));
                }
            }
            return rows;
        }

        private static void copyDirectoryContents(Path source, Path target) throws IOException {
            try (Stream<Path> paths = Files.walk(source)) {
                for (Path path : (Iterable<Path>) paths::iterator) {
                    Path targetPath = target.resolve(source.relativize(path));
                    if (Files.isDirectory(path)) {
                        Files.createDirectories(targetPath);
                    } else {
                        Files.copy(path, targetPath);
                    }
                }
            }
        }
    }

    private static DropwizardTestSupport<JudgelsServerApplicationConfiguration> createSupport(Path baseDataDir) {
        DataSourceFactory dbConfig = new DataSourceFactory();
        dbConfig.setDriverClass(Driver.class.getName());
        dbConfig.setUrl(DB_URL);
        dbConfig.setProperties(Map.of(
                DIALECT, H2Dialect.class.getName(),
                HBM2DDL_AUTO, "create",
                GENERATE_STATISTICS, "false"));

        WebSecurityConfiguration webSecurityConfig = new WebSecurityConfiguration.Builder()
                .build();

        JudgelsServerGradingConfiguration gradingConfig = new JudgelsServerGradingConfiguration.Builder()
                .gradingRequestQueueName("grading-request")
                .gradingResponseQueueName("grading-response")
                .fakeGraderEnabled(true)
                .build();

        TrainingConfiguration trainingConfig = new TrainingConfiguration.Builder()
                .enabled(true)
                .statsConfig(new StatsConfiguration.Builder().enabled(true).build())
                .build();

        RatingConfiguration ratingConfig = new RatingConfiguration.Builder()
                .enabled(true)
                .build();

        JudgelsServerConfiguration.Builder judgelsConfigBuilder = new JudgelsServerConfiguration.Builder()
                .baseDataDir(baseDataDir.toAbsolutePath())
                .gradingConfig(gradingConfig)
                .mailerConfig(new MailerConfiguration.Builder()
                        .host("localhost")
                        .port(9250)
                        .useSsl(false)
                        .username("wiser")
                        .password("wiser")
                        .sender("noreply@wiser.com")
                        .build())
                .superadminConfig(SuperadminConfiguration.DEFAULT)
                .trainingConfig(trainingConfig)
                .ratingConfig(ratingConfig);

        if (System.getenv("CI") != null) {
            judgelsConfigBuilder.rabbitMQConfig(RabbitMQConfiguration.DEFAULT);
        }

        JudgelsServerConfiguration judgelsConfig = judgelsConfigBuilder.build();

        JudgelsServerApplicationConfiguration config = new JudgelsServerApplicationConfiguration(
                dbConfig,
                webSecurityConfig,
                judgelsConfig) {
            {
                DefaultServerFactory serverFactory = (DefaultServerFactory) getServerFactory();

                HttpConnectorFactory appConnector = new HttpConnectorFactory();
                appConnector.setPort(9090);
                serverFactory.setApplicationConnectors(List.of(appConnector));

                HttpConnectorFactory adminConnector = new HttpConnectorFactory();
                adminConnector.setPort(9091);
                serverFactory.setAdminConnectors(List.of(adminConnector));
            }
        };

        return new DropwizardTestSupport<>(JudgelsServerApplication.class, config);
    }

    protected static <T> T createClient(Class<T> clientClass) {
        return FeignClients.create(clientClass, getLocalUrl());
    }

    protected static String getLocalUrl() {
        return "http://localhost:" + app.getLocalPort();
    }

    /**
     * Checks which users may make the given calls, e.g.:
     *
     * <pre>
     * assertAccess(token -> managerClient.getManagers(token, contest.getJid()))
     *         .forbidden(SUPERVISOR, CONTESTANT, USER)
     *         .permitted(ADMIN, MANAGER);
     * </pre>
     *
     * <p>With several calls, each of them is checked on its own. A permitted call takes effect, so check the forbidden
     * users first when it could change what they may do.
     */
    protected static AccessAssert assertAccess(ApiCall... calls) {
        return new AccessAssert(calls);
    }

    protected static void assertPermitted(ThrowingCallable callable) {
        assertThatCode(callable).doesNotThrowAnyException();
    }

    protected static AbstractThrowableAssert<?, ? extends Throwable> assertBadRequest(ThrowingCallable callable) {
        return assertThatThrownBy(callable).hasFieldOrPropertyWithValue("code", 400);
    }

    protected static void assertUnauthorized(ThrowingCallable callable) {
        assertThatThrownBy(callable).hasFieldOrPropertyWithValue("code", 401);
    }

    protected static AbstractThrowableAssert<?, ? extends Throwable> assertForbidden(ThrowingCallable callable) {
        return assertThatThrownBy(callable).hasFieldOrPropertyWithValue("code", 403);
    }

    protected static AbstractThrowableAssert<?, ? extends Throwable> assertNotFound(ThrowingCallable callable) {
        return assertThatThrownBy(callable).hasFieldOrPropertyWithValue("code", 404);
    }

    protected static User createUser(String username) {
        return createClient(UserClient.class).createUser(superadminToken, new UserData.Builder()
                .username(username)
                .password("pass")
                .email(username + "@domain.com")
                .build());
    }

    protected static void grantProblemWriter(User user) {
        grantRoles(user, UserRole.PROBLEM_WRITER);
    }

    protected static void grantRoles(User user, UserRole... roles) {
        createClient(UserRoleClient.class).addRoles(superadminToken, new UserRolesAddData.Builder()
                .addUsernames(user.getUsername())
                .addRoles(roles)
                .build());
    }

    protected static void removeRoles(User user, UserRole... roles) {
        createClient(UserRoleClient.class).removeRoles(superadminToken, new UserRolesRemoveData.Builder()
                .addUsernames(user.getUsername())
                .addRoles(roles)
                .build());
    }

    protected static String getToken(User user) {
        String token = createClient(SessionClient.class)
                .logIn(Credentials.of(user.getUsername(), "pass"))
                .getToken();
        TOKENS_BY_USERNAME.put(user.getUsername(), token);
        return token;
    }

    /** Returns the latest token given by {@link #getToken} to the user, or an empty one for {@link #GUEST}. */
    protected static String tokenOf(String username) {
        String token = TOKENS_BY_USERNAME.get(username);
        if (token == null) {
            throw new IllegalArgumentException("No token for " + username + "; call getToken() first");
        }
        return token;
    }

    protected static Problem createBundleProblem(String username, String slug) {
        return createProblem(username, slug, "Bundle");
    }

    protected static Problem createProblem(String username, String slug) {
        return createProblem(username, slug, "Batch");
    }

    protected static Problem createProblem(String username, String slug, String gradingEngine) {
        return createClient(ProblemClient.class).createProblem(tokenOf(username), new ProblemCreateData.Builder()
                .slug(slug)
                .gradingEngine(gradingEngine)
                .additionalNote("")
                .initialLanguage("en-US")
                .build());
    }

    protected static void updateProblemStatement(String username, Problem problem, String title, String text) {
        createClient(ProblemStatementClient.class).updateStatement(
                tokenOf(username),
                problem.getJid(),
                "en-US",
                new ProblemStatement.Builder()
                        .title(title)
                        .text(text)
                        .build());

        commitProblem(username, problem, "Update title");
    }

    protected static void commitProblem(String username, Problem problem, String title) {
        createClient(ProblemVersionClient.class).commitVersionLocalChanges(
                tokenOf(username),
                problem.getJid(),
                new ProblemVersionCommitData.Builder()
                        .title(title)
                        .description("")
                        .build());
    }

    /** Adds an item as a local change. Call {@link #commitProblem} after the last one, so that others see them. */
    protected static String createBundleProblemItem(
            String username,
            Problem problem,
            ItemType type,
            String meta,
            ItemConfig config) {

        ProblemItemClient itemClient = createClient(ProblemItemClient.class);

        String itemJid = itemClient
                .createItem(tokenOf(username), problem.getJid(), new ProblemItemCreateData.Builder().type(type).build())
                .getJid();
        itemClient.updateItem(tokenOf(username), problem.getJid(), itemJid, "en-US", new ProblemItemUpdateData.Builder()
                .type(type)
                .meta(meta)
                .config(config)
                .build());

        return itemJid;
    }

    protected static void createProblemEditorial(String username, Problem problem) {
        createClient(ProblemEditorialClient.class).createEditorial(
                tokenOf(username),
                problem.getJid(),
                new ProblemEditorialCreateData.Builder()
                        .initialLanguage("en-US")
                        .build());

        commitProblem(username, problem, "Add editorial");
    }

    protected static Lesson createLesson(String username, String slug) {
        return createClient(LessonClient.class).createLesson(tokenOf(username), new LessonCreateData.Builder()
                .slug(slug)
                .additionalNote("")
                .initialLanguage("en-US")
                .build());
    }

    protected static FormData file(String filename, String content) {
        return new FormData(MULTIPART_FORM_DATA, filename, content.getBytes());
    }

    protected static FormData zipFile(String filename, Map<String, String> contentsByFilename) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            for (Map.Entry<String, String> entry : contentsByFilename.entrySet()) {
                zip.putNextEntry(new ZipEntry(entry.getKey()));
                zip.write(entry.getValue().getBytes());
                zip.closeEntry();
            }
        }
        return new FormData(MULTIPART_FORM_DATA, filename, bytes.toByteArray());
    }

    /** Fetches a URL without logging in, the way a browser loads an image of a page. */
    protected static HttpResponse<String> fetch(String url) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).build();
        return HttpClient.newHttpClient().send(request, BodyHandlers.ofString());
    }

    /** Posts a JSON that a client cannot send, such as one with a null. */
    protected static HttpResponse<String> postJson(String token, String path, String json)
            throws IOException, InterruptedException {

        return sendJson("POST", token, path, json);
    }

    /** Same as {@link #postJson}, but with a PUT. */
    protected static HttpResponse<String> putJson(String token, String path, String json)
            throws IOException, InterruptedException {

        return sendJson("PUT", token, path, json);
    }

    private static HttpResponse<String> sendJson(String method, String token, String path, String json)
            throws IOException, InterruptedException {

        HttpRequest request = HttpRequest.newBuilder(URI.create(getLocalUrl() + path))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json")
                .method(method, BodyPublishers.ofString(json))
                .build();
        return HttpClient.newHttpClient().send(request, BodyHandlers.ofString());
    }

    protected static void assertNullRejected(String token, String path, String json, String field)
            throws IOException, InterruptedException {

        HttpResponse<String> response = postJson(token, path, json);
        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.body()).contains("Field '" + field + "' cannot be null", "send an empty string");
    }

    /** Returns a source file whose name tells the fake grader its verdict; see {@link judgels.grading.FakeGrader}. */
    protected static FormData sourceFile(String filename) {
        return file(filename, "int main() {}");
    }

    /** Returns the config of a question with choices "a" and "b". */
    protected static MultipleChoiceItemConfig multipleChoiceConfig(int score, int penalty, String correctAlias) {
        return new MultipleChoiceItemConfig.Builder()
                .statement("<p>Which one?</p>")
                .score(score)
                .penalty(penalty)
                .addChoices(
                        new MultipleChoiceItemConfig.Choice.Builder()
                                .alias("a")
                                .content("answer a")
                                .isCorrect(correctAlias.equals("a"))
                                .build(),
                        new MultipleChoiceItemConfig.Choice.Builder()
                                .alias("b")
                                .content("answer b")
                                .isCorrect(correctAlias.equals("b"))
                                .build())
                .build();
    }

    protected static ShortAnswerItemConfig shortAnswerConfig(int score, int penalty, String gradingRegex) {
        return new ShortAnswerItemConfig.Builder()
                .statement("<p>How many?</p>")
                .score(score)
                .penalty(penalty)
                .inputValidationRegex("\\d+")
                .gradingRegex(gradingRegex)
                .build();
    }

    protected static EssayItemConfig essayConfig(int score) {
        return new EssayItemConfig.Builder()
                .statement("<p>Explain.</p>")
                .score(score)
                .build();
    }

    protected static void executeSql(String sql, Object... params) {
        try (Connection connection = DriverManager.getConnection(DB_URL);
                PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                statement.setObject(i + 1, params[i]);
            }
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    /** Calls repeatedly until the result, which is then returned, satisfies the condition. */
    protected static <T> T awaitResult(Callable<T> callable, Predicate<T> condition) {
        AtomicReference<T> result = new AtomicReference<>();
        await().pollInterval(50, TimeUnit.MILLISECONDS).until(() -> {
            result.set(callable.call());
            return condition.test(result.get());
        });
        return result.get();
    }

    protected static String randomString() {
        return "string" + (int) (Math.random() * 1000000000);
    }

    protected interface ApiCall {
        void call(String token) throws Exception;
    }

    protected static final class AccessAssert {
        private final ApiCall[] calls;

        private AccessAssert(ApiCall... calls) {
            this.calls = calls;
        }

        public AccessAssert permitted(String... usernames) {
            assertSoftly(softly -> forEachCall(usernames, (description, callable) -> softly
                    .assertThatCode(callable)
                    .as("%s should be permitted", description)
                    .doesNotThrowAnyException()));
            return this;
        }

        public AccessAssert forbidden(String... usernames) {
            assertSoftly(softly -> forEachCall(usernames, (description, callable) -> softly
                    .assertThatCode(callable)
                    .as("%s should be forbidden", description)
                    .hasFieldOrPropertyWithValue("code", 403)));
            return this;
        }

        /** For calls that need a logged-in user. */
        public AccessAssert unauthorized(String... usernames) {
            assertSoftly(softly -> forEachCall(usernames, (description, callable) -> softly
                    .assertThatCode(callable)
                    .as("%s should have to log in", description)
                    .hasFieldOrPropertyWithValue("code", 401)));
            return this;
        }

        /** For calls that hide what exists from the users who may not see it. */
        public AccessAssert notFound(String... usernames) {
            assertSoftly(softly -> forEachCall(usernames, (description, callable) -> softly
                    .assertThatCode(callable)
                    .as("%s should get a not found error", description)
                    .hasFieldOrPropertyWithValue("code", 404)));
            return this;
        }

        private void forEachCall(String[] usernames, BiConsumer<String, ThrowingCallable> check) {
            for (String username : usernames) {
                String token = tokenOf(username);
                for (int i = 0; i < calls.length; i++) {
                    ApiCall call = calls[i];
                    String description = calls.length == 1 ? username : username + " in call #" + (i + 1);
                    check.accept(description, () -> call.call(token));
                }
            }
        }
    }
}
