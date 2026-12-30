package judgels.client;

import feign.Headers;
import feign.Param;
import feign.QueryMap;
import feign.RequestLine;
import java.util.List;
import judgels.api.user.User;
import judgels.api.user.UserData;
import judgels.api.user.UserUpdateData;
import judgels.api.user.UsersImportResponse;
import judgels.api.user.UsersResponse;

public interface UserClient {
    class GetUsersParams {
        public String term;
        public String orderBy;
    }

    @RequestLine("GET /api/v2/users")
    @Headers("Authorization: Bearer {token}")
    UsersResponse getUsers(@Param("token") String token, @QueryMap GetUsersParams params);

    @RequestLine("POST /api/v2/users")
    @Headers({"Authorization: Bearer {token}", "Content-Type: application/json"})
    User createUser(@Param("token") String token, UserData data);

    @RequestLine("POST /api/v2/users/{userJid}")
    @Headers({"Authorization: Bearer {token}", "Content-Type: application/json"})
    User updateUser(@Param("token") String token, @Param("userJid") String userJid, UserUpdateData data);

    @RequestLine("POST /api/v2/users/import")
    @Headers({"Authorization: Bearer {token}", "Content-Type: text/plain"})
    UsersImportResponse importUsers(@Param("token") String token, String csv);

    @RequestLine("GET /api/v2/users/{userJid}")
    @Headers("Authorization: Bearer {token}")
    User getUser(@Param("token") String token, @Param("userJid") String userJid);

    @RequestLine("GET /api/v2/users/username/{username}")
    @Headers("Authorization: Bearer {token}")
    User getUserByUsername(@Param("token") String token, @Param("username") String username);

    @RequestLine("GET /api/v2/users/me")
    @Headers("Authorization: Bearer {token}")
    User getMyself(@Param("token") String token);

    @RequestLine("POST /api/v2/users/export")
    @Headers("Content-Type: application/json")
    String exportUsers(List<String> usernames);

    @RequestLine("POST /api/v2/users/export")
    @Headers({"Authorization: Bearer {token}", "Content-Type: application/json"})
    String exportUsers(@Param("token") String token, List<String> usernames);
}
