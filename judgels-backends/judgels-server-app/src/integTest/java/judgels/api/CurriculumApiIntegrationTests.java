package judgels.api;

import static org.assertj.core.api.Assertions.assertThat;

import judgels.api.training.curriculum.Curriculum;
import judgels.api.training.curriculum.CurriculumUpdateData;
import judgels.client.CurriculumClient;
import org.junit.jupiter.api.Test;

class CurriculumApiIntegrationTests extends BaseTrainingApiIntegrationTests {
    private final CurriculumClient curriculumClient = createClient(CurriculumClient.class);

    @Test
    void update_get_curriculum() {
        assertThat(curriculumClient.getCurriculums().getData()).hasSize(1);
        Curriculum curriculum = curriculumClient.getCurriculums().getData().get(0);

        curriculum = curriculumClient.updateCurriculum(
                adminToken,
                curriculum.getJid(),
                new CurriculumUpdateData.Builder()
                        .name("New Curriculum")
                        .description("This is a new curriculum")
                        .build());
        assertThat(curriculum.getName()).isEqualTo("New Curriculum");
        assertThat(curriculum.getDescription()).contains("This is a new curriculum");

        assertThat(curriculumClient.getCurriculums().getData()).containsExactly(curriculum);
        assertThat(courseClient.getCourses(tokenOf(GUEST)).getCurriculum()).contains(curriculum);
    }

    @Test
    void access() {
        Curriculum curriculum = curriculumClient.getCurriculums().getData().get(0);

        assertAccess(token -> curriculumClient.updateCurriculum(
                token,
                curriculum.getJid(),
                new CurriculumUpdateData.Builder().name("Curriculum").build()))
                .forbidden(USER)
                .permitted(ADMIN);
    }
}
