package judgels.user.info;

import static jakarta.ws.rs.core.HttpHeaders.AUTHORIZATION;
import static jakarta.ws.rs.core.MediaType.APPLICATION_JSON;
import static judgels.core.JudgelsRequestChecks.checkAllowed;
import static judgels.core.JudgelsRequestChecks.checkFound;
import static judgels.core.JudgelsRequestChecks.checkNotTooLong;

import io.dropwizard.hibernate.UnitOfWork;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import judgels.api.user.User;
import judgels.api.user.info.UserInfo;
import judgels.core.api.AuthHeader;
import judgels.session.ActorChecker;
import judgels.user.UserRoleChecker;
import judgels.user.UserStore;

@Path("/api/v2/users/{userJid}/info")
public class UserInfoResource {
    @Inject protected ActorChecker actorChecker;
    @Inject protected UserRoleChecker roleChecker;
    @Inject protected UserStore userStore;
    @Inject protected UserInfoStore infoStore;

    @Inject public UserInfoResource() {}

    @GET
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public UserInfo getInfo(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("userJid") String userJid) {

        String actorJid = actorChecker.check(authHeader);
        checkAllowed(roleChecker.canManage(actorJid, userJid));

        User user = checkFound("User", userJid, userStore.getUserByJid(userJid));
        return infoStore.getInfo(user.getJid());
    }

    @POST
    @Consumes(APPLICATION_JSON)
    @Produces(APPLICATION_JSON)
    @UnitOfWork
    public UserInfo updateInfo(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("userJid") String userJid,
            UserInfo userInfo) {

        String actorJid = actorChecker.check(authHeader);
        checkAllowed(roleChecker.canManage(actorJid, userJid));

        User user = checkFound("User", userJid, userStore.getUserByJid(userJid));
        checkNotTooLong("name", userInfo.getName());
        checkNotTooLong("gender", userInfo.getGender());
        checkNotTooLong("country", userInfo.getCountry());
        checkNotTooLong("shirtSize", userInfo.getShirtSize());
        checkNotTooLong("institutionName", userInfo.getInstitutionName());
        checkNotTooLong("institutionCity", userInfo.getInstitutionCity());
        checkNotTooLong("institutionProvince", userInfo.getInstitutionProvince());
        checkNotTooLong("institutionCountry", userInfo.getInstitutionCountry());
        return infoStore.upsertInfo(user.getJid(), userInfo);
    }
}
