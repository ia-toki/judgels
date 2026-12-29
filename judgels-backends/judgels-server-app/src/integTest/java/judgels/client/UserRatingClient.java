package judgels.client;

import feign.Headers;
import feign.Param;
import feign.RequestLine;
import java.util.List;
import judgels.api.user.rating.UserRatingEvent;
import judgels.api.user.rating.UserRatingUpdateData;

public interface UserRatingClient {
    @RequestLine("GET /api/v2/user-rating/history?username={username}")
    List<UserRatingEvent> getRatingHistory(@Param("username") String username);

    @RequestLine("POST /api/v2/user-rating")
    @Headers({"Authorization: Bearer {token}", "Content-Type: application/json"})
    void updateRatings(@Param("token") String token, UserRatingUpdateData data);
}
