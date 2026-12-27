package judgels.client;

import feign.Headers;
import feign.Param;
import feign.RequestLine;
import judgels.api.training.curriculum.Curriculum;
import judgels.api.training.curriculum.CurriculumUpdateData;
import judgels.api.training.curriculum.CurriculumsResponse;

public interface CurriculumClient {
    @RequestLine("GET /api/v2/curriculums")
    CurriculumsResponse getCurriculums();

    @RequestLine("POST /api/v2/curriculums/{curriculumJid}")
    @Headers({"Authorization: Bearer {token}", "Content-Type: application/json"})
    Curriculum updateCurriculum(
            @Param("token") String token,
            @Param("curriculumJid") String curriculumJid,
            CurriculumUpdateData data);
}
