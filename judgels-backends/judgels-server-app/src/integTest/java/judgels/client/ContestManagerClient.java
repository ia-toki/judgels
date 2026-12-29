package judgels.client;

import feign.Headers;
import feign.Param;
import feign.RequestLine;
import judgels.api.contest.manager.ContestManagersResponse;
import judgels.api.user.UsersAddData;
import judgels.api.user.UsersAddResponse;
import judgels.api.user.UsersRemoveData;
import judgels.api.user.UsersRemoveResponse;

public interface ContestManagerClient {
    @RequestLine("GET /api/v2/contests/{contestJid}/managers")
    @Headers("Authorization: Bearer {token}")
    ContestManagersResponse getManagers(@Param("token") String token, @Param("contestJid") String contestJid);

    @RequestLine("POST /api/v2/contests/{contestJid}/managers/add")
    @Headers({"Authorization: Bearer {token}", "Content-Type: application/json"})
    UsersAddResponse addManagers(
            @Param("token") String token,
            @Param("contestJid") String contestJid,
            UsersAddData data);

    @RequestLine("POST /api/v2/contests/{contestJid}/managers/remove")
    @Headers({"Authorization: Bearer {token}", "Content-Type: application/json"})
    UsersRemoveResponse removeManagers(
            @Param("token") String token,
            @Param("contestJid") String contestJid,
            UsersRemoveData data);
}
