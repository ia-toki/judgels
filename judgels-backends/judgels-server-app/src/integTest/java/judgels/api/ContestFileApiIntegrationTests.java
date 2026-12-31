package judgels.api;

import static jakarta.ws.rs.core.MediaType.MULTIPART_FORM_DATA;
import static judgels.api.contest.module.ContestModuleType.FILE;
import static org.assertj.core.api.Assertions.assertThat;

import feign.form.FormData;
import java.io.IOException;
import java.util.List;
import judgels.api.contest.Contest;
import judgels.api.contest.file.ContestFile;
import judgels.api.contest.supervisor.SupervisorManagementPermission;
import judgels.client.ContestFileClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ContestFileApiIntegrationTests extends BaseContestApiIntegrationTests {
    private final ContestFileClient fileClient = createClient(ContestFileClient.class);

    private Contest contest;

    @BeforeEach
    void before() {
        contest = buildContestWithRoles()
                .supervisorWithManagementPermissions(SUPERVISOR_A, SupervisorManagementPermission.FILE)
                .supervisors(SUPERVISOR_B)
                .modules(FILE)
                .build();
    }

    @Test
    void upload_get_download_files() throws IOException {
        uploadFile("editorial.txt", "EDITORIAL");
        uploadFile("hints; part 2.txt", "HINT");

        for (String username : List.of(ADMIN, MANAGER, SUPERVISOR_A, SUPERVISOR_B)) {
            var response = fileClient.getFiles(tokenOf(username), contest.getJid());
            assertThat(response.getData()).as(username)
                    .extracting(ContestFile::getName)
                    .containsExactly("editorial.txt", "hints; part 2.txt");
            assertThat(response.getConfig().getCanManage()).as(username).isEqualTo(!username.equals(SUPERVISOR_B));
        }

        assertThat(downloadFile("hints; part 2.txt")).isEqualTo("HINT");

        uploadFile("hints; part 2.txt", "BETTER HINT");
        assertThat(downloadFile("hints; part 2.txt")).isEqualTo("BETTER HINT");
    }

    @Test
    void download_file__not_found() throws IOException {
        try (var response = fileClient.downloadFile(contest.getJid(), "bogus.txt")) {
            assertThat(response.status()).isEqualTo(404);
            assertThat(new String(response.body().asInputStream().readAllBytes()))
                    .contains("File 'bogus.txt' not found.");
        }
    }

    @Test
    void upload_get_files__forbidden() {
        disableModule(contest, FILE);

        var file = file("filename", "");
        assertAccess(
                token -> fileClient.uploadFile(token, contest.getJid(), file),
                token -> fileClient.getFiles(token, contest.getJid()))
                .forbidden(ADMIN, MANAGER, SUPERVISOR_A, SUPERVISOR_B, CONTESTANT, USER);
    }

    @Test
    void upload_file__access() {
        var file = file("filename", "");

        assertAccess(token -> fileClient.uploadFile(token, contest.getJid(), file))
                .unauthorized(GUEST)
                .forbidden(SUPERVISOR_B, CONTESTANT, USER)
                .permitted(ADMIN, MANAGER, SUPERVISOR_A);
    }

    @Test
    void get_files__access() {
        assertAccess(token -> fileClient.getFiles(token, contest.getJid()))
                .unauthorized(GUEST)
                .forbidden(CONTESTANT, USER)
                .permitted(ADMIN, MANAGER, SUPERVISOR_A, SUPERVISOR_B);
    }

    private void uploadFile(String filename, String content) {
        var file = new FormData(MULTIPART_FORM_DATA, filename, content.getBytes());
        fileClient.uploadFile(managerToken, contest.getJid(), file);
    }

    private String downloadFile(String filename) throws IOException {
        try (var response = fileClient.downloadFile(contest.getJid(), filename)) {
            assertThat(response.status()).isEqualTo(200);
            assertThat(response.headers().get("Content-Disposition"))
                    .containsExactly("attachment; filename=\"" + filename + "\"");
            return new String(response.body().asInputStream().readAllBytes());
        }
    }
}
