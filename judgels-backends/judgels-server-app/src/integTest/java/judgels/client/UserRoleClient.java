package judgels.client;

import feign.Headers;
import feign.Param;
import feign.QueryMap;
import feign.RequestLine;
import java.util.Set;
import judgels.api.user.UsersAddResponse;
import judgels.api.user.UsersRemoveResponse;
import judgels.api.user.role.UserRole;
import judgels.api.user.role.UserRolesAddData;
import judgels.api.user.role.UserRolesRemoveData;
import judgels.api.user.role.UserRolesResponse;

public interface UserRoleClient {
    class GetRolesParams {
        public Set<UserRole> role;
        public String term;
        public Integer page;
    }

    @RequestLine("GET /api/v2/user-roles")
    @Headers("Authorization: Bearer {token}")
    UserRolesResponse getRoles(@Param("token") String token, @QueryMap GetRolesParams params);

    @RequestLine("POST /api/v2/user-roles/add")
    @Headers({"Authorization: Bearer {token}", "Content-Type: application/json"})
    UsersAddResponse addRoles(@Param("token") String token, UserRolesAddData data);

    @RequestLine("POST /api/v2/user-roles/remove")
    @Headers({"Authorization: Bearer {token}", "Content-Type: application/json"})
    UsersRemoveResponse removeRoles(@Param("token") String token, UserRolesRemoveData data);
}
