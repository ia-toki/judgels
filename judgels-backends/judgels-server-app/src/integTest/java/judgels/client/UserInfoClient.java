package judgels.client;

import feign.Headers;
import feign.Param;
import feign.RequestLine;
import judgels.api.user.info.UserInfo;

public interface UserInfoClient {
    @RequestLine("GET /api/v2/users/{userJid}/info")
    @Headers("Authorization: Bearer {token}")
    UserInfo getInfo(@Param("token") String token, @Param("userJid") String userJid);

    @RequestLine("POST /api/v2/users/{userJid}/info")
    @Headers({"Authorization: Bearer {token}", "Content-Type: application/json"})
    UserInfo updateInfo(@Param("token") String token, @Param("userJid") String userJid, UserInfo userInfo);
}
