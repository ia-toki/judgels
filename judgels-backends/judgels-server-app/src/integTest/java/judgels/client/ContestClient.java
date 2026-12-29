package judgels.client;

import feign.Headers;
import feign.Param;
import feign.QueryMap;
import feign.RequestLine;
import judgels.api.contest.ActiveContestsResponse;
import judgels.api.contest.Contest;
import judgels.api.contest.ContestCreateData;
import judgels.api.contest.ContestDescription;
import judgels.api.contest.ContestUpdateData;
import judgels.api.contest.ContestsResponse;

public interface ContestClient {
    class GetContestsParams {
        public String term;
    }

    @RequestLine("GET /api/v2/contests")
    @Headers("Authorization: Bearer {token}")
    ContestsResponse getContests(@Param("token") String token, @QueryMap GetContestsParams params);

    @RequestLine("GET /api/v2/contests/active")
    @Headers("Authorization: Bearer {token}")
    ActiveContestsResponse getActiveContests(@Param("token") String token);

    @RequestLine("GET /api/v2/contests/{contestJid}")
    @Headers("Authorization: Bearer {token}")
    Contest getContest(@Param("token") String token, @Param("contestJid") String contestJid);

    @RequestLine("GET /api/v2/contests/slug/{contestSlug}")
    @Headers("Authorization: Bearer {token}")
    Contest getContestBySlug(@Param("token") String token, @Param("contestSlug") String contestSlug);

    @RequestLine("GET /api/v2/contests/{contestJid}/description")
    @Headers("Authorization: Bearer {token}")
    ContestDescription getContestDescription(@Param("token") String token, @Param("contestJid") String contestJid);

    @RequestLine("PUT /api/v2/contests/{contestJid}/description")
    @Headers({"Authorization: Bearer {token}", "Content-Type: application/json"})
    ContestDescription updateContestDescription(
            @Param("token") String token,
            @Param("contestJid") String contestJid,
            ContestDescription data);

    @RequestLine("POST /api/v2/contests/{contestJid}")
    @Headers({"Authorization: Bearer {token}", "Content-Type: application/json"})
    Contest updateContest(
            @Param("token") String token,
            @Param("contestJid") String contestJid,
            ContestUpdateData data);

    @RequestLine("POST /api/v2/contests/{contestJid}/virtual")
    @Headers("Authorization: Bearer {token}")
    void startVirtualContest(@Param("token") String token, @Param("contestJid") String contestJid);

    @RequestLine("POST /api/v2/contests/{contestJid}/virtual/reset")
    @Headers("Authorization: Bearer {token}")
    void resetVirtualContest(@Param("token") String token, @Param("contestJid") String contestJid);

    @RequestLine("POST /api/v2/contests")
    @Headers({"Authorization: Bearer {token}", "Content-Type: application/json"})
    Contest createContest(@Param("token") String token, ContestCreateData data);
}
