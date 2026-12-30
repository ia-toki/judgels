package judgels.api;

import static judgels.api.catalog.problem.ProblemErrors.PARTNER_USERNAMES_NOT_FOUND;
import static judgels.api.catalog.problem.ProblemErrors.PARTNER_USERNAMES_NOT_WRITERS;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import judgels.api.catalog.problem.ProblemPermissions;
import judgels.api.catalog.problem.partner.ProblemPartner;
import judgels.api.catalog.problem.partner.ProblemPartnerData;
import judgels.api.user.User;
import judgels.client.ProblemClient;
import judgels.client.ProblemPartnerClient;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ProblemPartnerApiIntegrationTests extends BaseCatalogApiIntegrationTests {
    private static final String ANDI = "andi";
    private static final String BUDI = "budi";

    private final ProblemClient problemClient = createClient(ProblemClient.class);
    private final ProblemPartnerClient partnerClient = createClient(ProblemPartnerClient.class);

    private static User andi;
    private static User budi;

    @BeforeAll
    static void beforeAll() {
        andi = createUser(ANDI);
        budi = createUser(BUDI);
        for (User writer : List.of(andi, budi)) {
            getToken(writer);
            grantProblemWriter(writer);
        }
    }

    @Test
    void set_get_partners() {
        String problemJid = createProblem(ADMIN, "problem").getJid();

        var response = partnerClient.getPartners(adminToken, problemJid);
        assertThat(response.getData()).isEmpty();
        assertThat(response.getProfilesMap()).isEmpty();

        partnerClient.setPartners(adminToken, problemJid, partnersData(ANDI, BUDI));
        response = partnerClient.getPartners(adminToken, problemJid);
        assertThat(response.getData()).containsExactlyInAnyOrder(partner(andi), partner(budi));
        assertThat(response.getProfilesMap()).containsOnlyKeys(andi.getJid(), budi.getJid());

        ProblemPermissions permissions = problemClient.getProblemPermissions(tokenOf(ANDI), problemJid);
        assertThat(permissions.getCanManage()).isFalse();
        assertThat(permissions.getReasonNotAllowedToSubmit()).isEmpty();

        partnerClient.setPartners(adminToken, problemJid, partnersData(BUDI));
        assertThat(partnerClient.getPartners(adminToken, problemJid).getData()).containsExactly(partner(budi));
        assertAccess(token -> problemClient.getProblem(token, problemJid))
                .forbidden(ANDI)
                .permitted(BUDI);
    }

    @Test
    void set_partners__bad_request() {
        createUser("caca");
        createUser("dudi");
        String problemJid = createProblem(ADMIN, "bad-partners-problem").getJid();

        assertBadRequest(() -> partnerClient.setPartners(adminToken, problemJid, partnersData(ANDI, "caca", "dudi")))
                .hasFieldOrPropertyWithValue("type", PARTNER_USERNAMES_NOT_WRITERS)
                .hasMessageContaining("Users are not problem writers: caca, dudi");
        assertBadRequest(() -> partnerClient.setPartners(adminToken, problemJid, partnersData(ANDI, "bogus")))
                .hasFieldOrPropertyWithValue("type", PARTNER_USERNAMES_NOT_FOUND)
                .hasMessageContaining("Users not found: bogus");
        assertBadRequest(() -> partnerClient.setPartners(adminToken, problemJid, partnersData(ANDI, ANDI)))
                .hasMessageContaining("Partner usernames must be unique");

        String[] tooManyUsernames = IntStream.rangeClosed(1, 101).mapToObj(i -> "user" + i).toArray(String[]::new);
        assertBadRequest(() -> partnerClient.setPartners(adminToken, problemJid, partnersData(tooManyUsernames)))
                .hasMessageContaining("Cannot set more than 100 partners.");

        assertThat(partnerClient.getPartners(adminToken, problemJid).getData()).isEmpty();
    }

    @Test
    void set_get_partners__access() {
        String problemJid = createProblem(ADMIN, "access-problem").getJid();
        partnerClient.setPartners(adminToken, problemJid, partnersData(ANDI));

        assertAccess(
                token -> partnerClient.getPartners(token, problemJid),
                token -> partnerClient.setPartners(token, problemJid, partnersData(ANDI)))
                .unauthorized(GUEST)
                .forbidden(USER, ANDI)
                .permitted(ADMIN);
    }

    private static List<ProblemPartnerData> partnersData(String... usernames) {
        return Stream.of(usernames)
                .<ProblemPartnerData>map(username -> new ProblemPartnerData.Builder().username(username).build())
                .toList();
    }

    private static ProblemPartner partner(User user) {
        return new ProblemPartner.Builder().userJid(user.getJid()).build();
    }
}
