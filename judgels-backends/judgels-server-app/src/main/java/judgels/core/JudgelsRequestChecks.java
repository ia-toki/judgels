package judgels.core;

import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.NotFoundException;
import java.time.Duration;
import java.util.Collection;
import java.util.Optional;
import java.util.regex.Pattern;

public class JudgelsRequestChecks {
    // Keep in sync with the Slug validation of the forms in judgels-client.
    private static final Pattern SLUG_PATTERN = Pattern.compile("[a-zA-Z0-9-]{3,75}");
    private static final int MAX_NAME_LENGTH = 150;
    // Keep in sync with the Alias validation of the forms in judgels-client.
    private static final Pattern ALIAS_PATTERN = Pattern.compile("[a-zA-Z0-9-]{1,20}");
    private static final int MAX_COLUMN_LENGTH = 255;

    private JudgelsRequestChecks() {}

    public static <T> T checkFound(Optional<T> obj) {
        return obj.orElseThrow(() -> new NotFoundException("Not found."));
    }

    /** Same as above, for a request that refers to several things: the message says which one is not found. */
    public static <T> T checkFound(String type, String id, Optional<T> obj) {
        return obj.orElseThrow(() -> new NotFoundException(type + " '" + id + "' not found."));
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
            throw new ForbiddenException("You are not allowed to do this.");
        }
    }

    public static void checkAllowed(Optional<String> reasonNotAllowed) {
        if (reasonNotAllowed.isPresent()) {
            throw new ForbiddenException(reasonNotAllowed.get());
        }
    }

    public static void checkSlugValid(String slug) {
        if (!SLUG_PATTERN.matcher(slug).matches()) {
            throw new BadRequestException("Invalid slug: '" + slug + "'. "
                    + "It must contain between 3 and 75 alphanumeric characters or dashes.");
        }
    }

    /** Checks the slug of a partial update. An unchanged one is fine, because older slugs may not be valid. */
    public static void checkSlugValid(Optional<String> slug, String currentSlug) {
        if (slug.isPresent() && !slug.get().equals(currentSlug)) {
            checkSlugValid(slug.get());
        }
    }

    public static void checkNameValid(String name) {
        if (name.isEmpty() || name.length() > MAX_NAME_LENGTH) {
            throw new BadRequestException("The name must contain between 1 and " + MAX_NAME_LENGTH + " characters.");
        }
    }

    public static void checkTitleValid(String title) {
        if (title.isEmpty() || title.length() > MAX_COLUMN_LENGTH) {
            throw new BadRequestException("The title must contain between 1 and " + MAX_COLUMN_LENGTH + " characters.");
        }
    }

    public static void checkAliasesValid(Collection<String> aliases) {
        for (String alias : aliases) {
            if (!ALIAS_PATTERN.matcher(alias).matches()) {
                throw new BadRequestException("Invalid alias: '" + alias + "'. "
                        + "It must contain between 1 and 20 alphanumeric characters or dashes.");
            }
        }
    }

    public static void checkNotTooLong(String field, Optional<String> value) {
        if (value.isPresent() && value.get().length() > MAX_COLUMN_LENGTH) {
            throw new BadRequestException(
                    "Field '" + field + "' cannot contain more than " + MAX_COLUMN_LENGTH + " characters.");
        }
    }

    public static void checkNotNegative(String field, Optional<Duration> duration) {
        if (duration.isPresent() && duration.get().isNegative()) {
            throw new BadRequestException("Field '" + field + "' cannot be negative.");
        }
    }
}
