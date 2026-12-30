package judgels.profile;

import static jakarta.ws.rs.core.MediaType.APPLICATION_JSON;

import io.dropwizard.hibernate.UnitOfWork;
import jakarta.inject.Inject;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import judgels.api.profile.Profile;
import judgels.api.profile.ProfileDetails;
import judgels.persistence.api.Page;

// Deprecated: The old /top and /basic paths of the profile endpoints, now in ProfileResource.
@Path("/api/v2/profiles")
public class LegacyProfileResource {
    @Inject protected ProfileResource profileResource;

    @Inject public LegacyProfileResource() {}

    @GET
    @Path("/top")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public Page<Profile> getTopRatedProfiles(
            @QueryParam("page") @DefaultValue("1") int pageNumber,
            @QueryParam("pageSize") @DefaultValue("50") int pageSize) {

        return profileResource.getTopRatedProfiles(pageNumber, pageSize);
    }

    @GET
    @Path("/username/{username}/basic")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ProfileDetails getBasicProfileByUsername(@PathParam("username") String username) {
        return profileResource.getProfileByUsername(username);
    }

    @GET
    @Path("/{userJid}/basic")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ProfileDetails getBasicProfile(@PathParam("userJid") String userJid) {
        return profileResource.getProfile(userJid);
    }
}
