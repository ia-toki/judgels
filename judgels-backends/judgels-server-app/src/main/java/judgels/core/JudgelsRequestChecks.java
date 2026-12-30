package judgels.core;

import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.NotFoundException;
import java.util.Optional;

public class JudgelsRequestChecks {
    private JudgelsRequestChecks() {}

    public static <T> T checkFound(Optional<T> obj) {
        return obj.orElseThrow(NotFoundException::new);
    }

    /** Checks a query param or a field of a multipart form, which is null when it is not given. */
    public static <T> T checkRequired(String name, T value) {
        if (value == null) {
            throw new BadRequestException(name + " is required");
        }
        return value;
    }

    public static void checkAllowed(boolean allowed) {
        if (!allowed) {
            throw new ForbiddenException();
        }
    }

    public static void checkAllowed(Optional<String> reasonNotAllowed) {
        if (reasonNotAllowed.isPresent()) {
            throw new ForbiddenException(reasonNotAllowed.get());
        }
    }

    /** Checks a field of a partial update that cannot be cleared. */
    public static void checkNotEmpty(String field, Optional<String> value) {
        if (value.isPresent() && value.get().isEmpty()) {
            throw new BadRequestException("Field '" + field + "' cannot be empty");
        }
    }
}
