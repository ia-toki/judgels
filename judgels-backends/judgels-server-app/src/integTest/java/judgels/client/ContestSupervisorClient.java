package judgels.client;

import feign.Headers;
import feign.Param;
import feign.RequestLine;
import judgels.api.contest.supervisor.ContestSupervisorsAddData;
import judgels.api.contest.supervisor.ContestSupervisorsResponse;
import judgels.api.user.UsersAddResponse;
import judgels.api.user.UsersRemoveData;
import judgels.api.user.UsersRemoveResponse;

public interface ContestSupervisorClient {
    @RequestLine("GET /api/v2/contests/{contestJid}/supervisors")
    @Headers("Authorization: Bearer {token}")
    ContestSupervisorsResponse getSupervisors(@Param("token") String token, @Param("contestJid") String contestJid);

    @RequestLine("POST /api/v2/contests/{contestJid}/supervisors/add")
    @Headers({"Authorization: Bearer {token}", "Content-Type: application/json"})
    UsersAddResponse addSupervisors(
            @Param("token") String token,
            @Param("contestJid") String contestJid,
            ContestSupervisorsAddData data);

    @RequestLine("POST /api/v2/contests/{contestJid}/supervisors/remove")
    @Headers({"Authorization: Bearer {token}", "Content-Type: application/json"})
    UsersRemoveResponse removeSupervisors(
            @Param("token") String token,
            @Param("contestJid") String contestJid,
            UsersRemoveData data);
}
