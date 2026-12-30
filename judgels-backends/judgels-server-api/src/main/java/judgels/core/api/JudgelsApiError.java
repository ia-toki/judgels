package judgels.core.api;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.annotation.Nullable;
import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class JudgelsApiError {
    private final int code;
    @Nullable private final String type;
    private final String message;
    @Nullable private final Map<String, Object> args;

    @JsonCreator
    public JudgelsApiError(
            @JsonProperty("code") int code,
            @JsonProperty("type") @Nullable String type,
            @JsonProperty("message") String message,
            @JsonProperty("args") @Nullable Map<String, Object> args) {

        this.code = code;
        this.type = type;
        this.message = message;
        this.args = args;
    }

    public JudgelsApiError(int code, String message) {
        this(code, null, message, null);
    }

    @JsonProperty("code")
    public Integer getCode() {
        return this.code;
    }

    @JsonProperty("type")
    @Nullable
    public String getType() {
        return this.type;
    }

    @JsonProperty("message")
    public String getMessage() {
        return this.message;
    }

    @JsonProperty("args")
    @Nullable
    public Map<String, Object> getArgs() {
        return this.args;
    }
}
