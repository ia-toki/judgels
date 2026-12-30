package judgels.api.catalog.problem;

import jakarta.ws.rs.core.Response.Status;
import java.util.Collection;
import judgels.core.api.JudgelsApiException;

public class ProblemErrors {
    private ProblemErrors() {}

    public static final String SLUG_ALREADY_EXISTS = "ProblemSlugAlreadyExists";
    public static final String TYPES_MISMATCHED = "ProblemTypesMismatched";
    public static final String SETTER_USERNAMES_NOT_FOUND = "ProblemSetterUsernamesNotFound";
    public static final String PARTNER_USERNAMES_NOT_FOUND = "ProblemPartnerUsernamesNotFound";
    public static final String PARTNER_USERNAMES_NOT_WRITERS = "ProblemPartnerUsernamesNotWriters";
    public static final String VERSION_LOCAL_CHANGES_OUTDATED = "ProblemVersionLocalChangesOutdated";
    public static final String VERSION_LOCAL_CHANGES_CONFLICT = "ProblemVersionLocalChangesConflict";

    public static JudgelsApiException slugAlreadyExists(String slug) {
        return new JudgelsApiException(
                Status.BAD_REQUEST,
                SLUG_ALREADY_EXISTS,
                "Problem slug '" + slug + "' already exists.");
    }

    public static JudgelsApiException typesMismatched(Collection<String> slugs) {
        return new JudgelsApiException(
                Status.BAD_REQUEST,
                TYPES_MISMATCHED,
                "Wrong type for problems: " + String.join(", ", slugs));
    }

    public static JudgelsApiException setterUsernamesNotFound(Collection<String> usernames) {
        return new JudgelsApiException(
                Status.BAD_REQUEST,
                SETTER_USERNAMES_NOT_FOUND,
                "Users not found: " + String.join(", ", usernames));
    }

    public static JudgelsApiException partnerUsernamesNotFound(Collection<String> usernames) {
        return new JudgelsApiException(
                Status.BAD_REQUEST,
                PARTNER_USERNAMES_NOT_FOUND,
                "Users not found: " + String.join(", ", usernames));
    }

    public static JudgelsApiException partnerUsernamesNotWriters(Collection<String> usernames) {
        return new JudgelsApiException(
                Status.BAD_REQUEST,
                PARTNER_USERNAMES_NOT_WRITERS,
                "Users are not problem writers: " + String.join(", ", usernames));
    }

    public static JudgelsApiException versionLocalChangesOutdated() {
        return new JudgelsApiException(
                Status.BAD_REQUEST,
                VERSION_LOCAL_CHANGES_OUTDATED,
                "There are newer committed changes. Rebase your local changes first.");
    }

    public static JudgelsApiException versionLocalChangesConflict() {
        return new JudgelsApiException(
                Status.BAD_REQUEST,
                VERSION_LOCAL_CHANGES_CONFLICT,
                "Your local changes conflict with the newer committed changes. "
                        + "Save them elsewhere, discard them, then reapply them.");
    }
}
