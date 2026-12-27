package judgels.client;

import feign.Headers;
import feign.Param;
import feign.RequestLine;
import judgels.api.contest.web.ContestWebConfig;
import judgels.api.contest.web.ContestWithWebConfig;

public interface ContestWebClient {
    @RequestLine("GET /api/v2/contest-web/{contestJid}/config")
    @Headers("Authorization: Bearer {token}")
    ContestWebConfig getWebConfig(@Param("token") String token, @Param("contestJid") String contestJid);

    @RequestLine("GET /api/v2/contest-web/{contestJid}/with-config")
    @Headers("Authorization: Bearer {token}")
    ContestWithWebConfig getContestByJidWithWebConfig(
            @Param("token") String token,
            @Param("contestJid") String contestJid);

    @RequestLine("GET /api/v2/contest-web/slug/{contestSlug}/with-config")
    @Headers("Authorization: Bearer {token}")
    ContestWithWebConfig getContestBySlugWithWebConfig(
            @Param("token") String token,
            @Param("contestSlug") String contestSlug);
}
