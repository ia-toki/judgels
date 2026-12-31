package judgels.user.rating;

import static com.google.common.base.Preconditions.checkArgument;
import static jakarta.ws.rs.core.HttpHeaders.AUTHORIZATION;
import static jakarta.ws.rs.core.MediaType.APPLICATION_JSON;
import static judgels.core.JudgelsRequestChecks.checkAllowed;
import static judgels.core.JudgelsRequestChecks.checkFound;
import static judgels.core.JudgelsRequestChecks.checkRequired;

import com.google.common.collect.Sets;
import io.dropwizard.hibernate.UnitOfWork;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import judgels.api.user.rating.UserRatingEvent;
import judgels.api.user.rating.UserRatingUpdateData;
import judgels.core.api.AuthHeader;
import judgels.session.ActorChecker;
import judgels.user.UserStore;
import judgels.user.role.ContestAdminRoleChecker;

@Path("/api/v2/user-rating")
public class UserRatingResource {
    @Inject protected ActorChecker actorChecker;
    @Inject protected ContestAdminRoleChecker roleChecker;
    @Inject protected UserRatingStore ratingStore;
    @Inject protected UserStore userStore;

    @Inject public UserRatingResource() {}

    @POST
    @Consumes(APPLICATION_JSON)
    @UnitOfWork
    public void updateRatings(@HeaderParam(AUTHORIZATION) AuthHeader authHeader, UserRatingUpdateData data) {
        String actorJid = actorChecker.check(authHeader);
        checkAllowed(roleChecker.isAdmin(actorJid));

        Set<String> userJids = data.getRatingsMap().keySet();
        Set<String> userJidsNotFound = Sets.difference(userJids, userStore.getUsersByJids(userJids).keySet());
        checkArgument(
                userJidsNotFound.isEmpty(), "Users not found: %s", String.join(", ", new TreeSet<>(userJidsNotFound)));

        ratingStore.updateRatings(data.getTime(), data.getEventJid(), data.getRatingsMap());
    }

    @GET
    @Path("/history")
    @Consumes(APPLICATION_JSON)
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public List<UserRatingEvent> getRatingHistory(@QueryParam("username") String username) {
        checkRequired("username", username);
        String userJid = checkFound("User", username, userStore.translateUsernameToJid(username));
        return ratingStore.getUserRatingEvents(userJid);
    }
}
