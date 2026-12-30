package judgels.core.api;

import jakarta.annotation.Nullable;
import jakarta.ws.rs.core.Response;
import java.util.Map;

/**
 * An error that the client handles in its own way, e.g. by showing it below a form field. The type tells which
 * error it is, and the message explains it to the user. Any other error needs only a message.
 */
public class JudgelsApiException extends RuntimeException {
    private final int code;
    private final String type;
    private final String message;
    @Nullable private final Map<String, Object> args;

    public JudgelsApiException(
            Response.Status status,
            String type,
            String message,
            @Nullable Map<String, Object> args) {

        super((Throwable) null);

        this.code = status.getStatusCode();
        this.type = type;
        this.message = message;
        this.args = args;
    }

    public JudgelsApiException(Response.Status status, String type, String message) {
        this(status, type, message, null);
    }

    public int getCode() {
        return code;
    }

    public String getType() {
        return type;
    }

    @Override
    public String getMessage() {
        return message;
    }

    @Nullable
    public Map<String, Object> getArgs() {
        return args;
    }
}
