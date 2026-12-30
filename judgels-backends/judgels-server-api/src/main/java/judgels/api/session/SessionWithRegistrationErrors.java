package judgels.api.session;

import jakarta.ws.rs.core.Response.Status;
import java.util.Map;
import judgels.core.api.JudgelsApiException;

public class SessionWithRegistrationErrors {
    private SessionWithRegistrationErrors() {}

    public static final String USER_NOT_ACTIVATED = "UserNotActivated";

    public static JudgelsApiException userNotActivated(String email) {
        return new JudgelsApiException(
                Status.FORBIDDEN,
                USER_NOT_ACTIVATED,
                "The account has not been activated yet.",
                Map.of("email", email));
    }
}
