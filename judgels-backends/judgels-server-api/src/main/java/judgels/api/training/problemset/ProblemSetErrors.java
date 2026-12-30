package judgels.api.training.problemset;

import jakarta.ws.rs.core.Response.Status;
import java.util.Collection;
import judgels.core.api.JudgelsApiException;

public class ProblemSetErrors {
    private ProblemSetErrors() {}

    public static final String SLUG_ALREADY_EXISTS = "ProblemSetSlugAlreadyExists";
    public static final String ARCHIVE_SLUG_NOT_FOUND = "ArchiveSlugNotFound";
    public static final String PROBLEM_SLUGS_NOT_ALLOWED = "ProblemSetProblemSlugsNotAllowed";
    public static final String CONTEST_SLUGS_NOT_ALLOWED = "ContestSlugsNotAllowed";

    public static JudgelsApiException slugAlreadyExists(String slug) {
        return new JudgelsApiException(
                Status.BAD_REQUEST,
                SLUG_ALREADY_EXISTS,
                "Problem set slug '" + slug + "' already exists.");
    }

    public static JudgelsApiException archiveSlugNotFound(String archiveSlug) {
        return new JudgelsApiException(
                Status.BAD_REQUEST,
                ARCHIVE_SLUG_NOT_FOUND,
                "Archive slug '" + archiveSlug + "' not found.");
    }

    public static JudgelsApiException problemSlugsNotAllowed(Collection<String> slugs) {
        return new JudgelsApiException(
                Status.BAD_REQUEST,
                PROBLEM_SLUGS_NOT_ALLOWED,
                "Problems not found or not allowed: " + String.join(", ", slugs));
    }

    public static JudgelsApiException contestSlugsNotAllowed(Collection<String> contestSlugs) {
        return new JudgelsApiException(
                Status.BAD_REQUEST,
                CONTEST_SLUGS_NOT_ALLOWED,
                "Contests not found or not allowed: " + String.join(", ", contestSlugs));
    }
}
