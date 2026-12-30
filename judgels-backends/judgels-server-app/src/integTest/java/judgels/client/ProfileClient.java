package judgels.client;

import feign.Param;
import feign.RequestLine;
import judgels.api.profile.Profile;
import judgels.api.profile.ProfileDetails;
import judgels.persistence.api.Page;

public interface ProfileClient {
    @RequestLine("GET /api/v2/profiles")
    Page<Profile> getTopRatedProfiles();

    @RequestLine("GET /api/v2/profiles/username/{username}")
    ProfileDetails getProfileByUsername(@Param("username") String username);

    @RequestLine("GET /api/v2/profiles/{userJid}")
    ProfileDetails getProfile(@Param("userJid") String userJid);
}
