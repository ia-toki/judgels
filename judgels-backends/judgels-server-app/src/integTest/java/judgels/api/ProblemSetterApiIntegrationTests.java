package judgels.api;

import static judgels.api.catalog.problem.ProblemErrors.SETTER_USERNAMES_NOT_FOUND;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import judgels.api.catalog.problem.setter.ProblemSetterRole;
import judgels.api.user.User;
import judgels.client.ProblemSetterClient;
import judgels.client.ProblemVersionClient;
import org.junit.jupiter.api.Test;

class ProblemSetterApiIntegrationTests extends BaseCatalogApiIntegrationTests {
    private final ProblemSetterClient setterClient = createClient(ProblemSetterClient.class);
    private final ProblemVersionClient versionClient = createClient(ProblemVersionClient.class);

    @Test
    void set_get_setters() {
        User writer = createUser("writer");
        User tester = createUser("tester");

        String problemJid = createProblem(ADMIN, "problem").getJid();

        var response = setterClient.getSetters(adminToken, problemJid);
        assertThat(response.getData()).isEmpty();
        assertThat(response.getProfilesMap()).isEmpty();

        Map<ProblemSetterRole, List<String>> setterUsernamesMap = Map.of(
                ProblemSetterRole.WRITER, List.of(writer.getUsername()),
                ProblemSetterRole.TESTER, List.of(tester.getUsername(), writer.getUsername()));

        setterClient.setSetters(adminToken, problemJid, setterUsernamesMap);

        response = setterClient.getSetters(adminToken, problemJid);
        assertThat(response.getData()).isEqualTo(Map.of(
                ProblemSetterRole.WRITER, List.of(writer.getJid()),
                ProblemSetterRole.TESTER, List.of(tester.getJid(), writer.getJid())));
        assertThat(response.getProfilesMap()).containsOnlyKeys(writer.getJid(), tester.getJid());

        setterClient.setSetters(
                adminToken, problemJid, Map.of(ProblemSetterRole.TESTER, List.of(tester.getUsername())));

        response = setterClient.getSetters(adminToken, problemJid);
        assertThat(response.getData()).isEqualTo(Map.of(ProblemSetterRole.TESTER, List.of(tester.getJid())));

        // Setters are not part of the problem's files.
        assertThat(versionClient.hasVersionLocalChanges(adminToken, problemJid)).isFalse();
    }

    @Test
    void set_setters__bad_request() {
        String problemJid = createProblem(ADMIN, "problem").getJid();
        setterClient.setSetters(adminToken, problemJid, Map.of(ProblemSetterRole.WRITER, List.of(USER)));

        assertBadRequest(() -> setterClient
                .setSetters(adminToken, problemJid, Map.of(ProblemSetterRole.EDITORIALIST, List.of("bogus"))))
                .hasFieldOrPropertyWithValue("type", SETTER_USERNAMES_NOT_FOUND)
                .hasMessageContaining("Users not found: bogus");
        assertBadRequest(() -> setterClient
                .setSetters(adminToken, problemJid, Map.of(ProblemSetterRole.TESTER, List.of(USER, USER))))
                .hasMessageContaining("The usernames of a role must be unique: TESTER");

        assertThat(setterClient.getSetters(adminToken, problemJid).getData())
                .isEqualTo(Map.of(ProblemSetterRole.WRITER, List.of(user.getJid())));
    }

    @Test
    void set_get_setters__access() {
        String problemJid = createProblem(ADMIN, "problem").getJid();

        assertAccess(
                token -> setterClient.getSetters(token, problemJid),
                token -> setterClient.setSetters(token, problemJid, Map.of()))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN);
    }
}
