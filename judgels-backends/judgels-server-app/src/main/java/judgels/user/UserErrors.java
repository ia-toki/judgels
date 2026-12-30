package judgels.user;

import jakarta.ws.rs.core.Response.Status;
import java.util.HashMap;
import java.util.Map;
import judgels.core.api.JudgelsApiException;

public class UserErrors {
    private UserErrors() {}

    public static final String INVALID_USERNAME = "InvalidUsername";
    public static final String USERNAME_ALREADY_EXISTS = "UsernameAlreadyExists";
    public static final String EMAIL_ALREADY_EXISTS = "EmailAlreadyExists";
    public static final String INVALID_EMAIL = "InvalidEmail";
    public static final String EMPTY_PASSWORD = "EmptyPassword";

    public static JudgelsApiException invalidUsername(String username) {
        Map<String, Object> args = new HashMap<>();
        args.put("username", username);
        return new JudgelsApiException(Status.BAD_REQUEST, INVALID_USERNAME, args);
    }

    public static JudgelsApiException usernameAlreadyExists(String username) {
        Map<String, Object> args = new HashMap<>();
        args.put("username", username);
        return new JudgelsApiException(Status.BAD_REQUEST, USERNAME_ALREADY_EXISTS, args);
    }

    public static JudgelsApiException emailAlreadyExists(String email) {
        Map<String, Object> args = new HashMap<>();
        args.put("email", email);
        return new JudgelsApiException(Status.BAD_REQUEST, EMAIL_ALREADY_EXISTS, args);
    }

    public static JudgelsApiException invalidEmail(String email) {
        Map<String, Object> args = new HashMap<>();
        args.put("email", email);
        return new JudgelsApiException(Status.BAD_REQUEST, INVALID_EMAIL, args);
    }

    public static JudgelsApiException emptyPassword() {
        return new JudgelsApiException(Status.BAD_REQUEST, EMPTY_PASSWORD);
    }
}
