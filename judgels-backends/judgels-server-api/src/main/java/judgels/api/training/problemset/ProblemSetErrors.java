package judgels.api.training.problemset;

import jakarta.ws.rs.core.Response.Status;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import judgels.core.api.JudgelsApiException;

public class ProblemSetErrors {
    private ProblemSetErrors() {}

    public static final String SLUG_ALREADY_EXISTS = "ProblemSetSlugAlreadyExists";
    public static final String ARCHIVE_SLUG_NOT_FOUND = "ArchiveSlugNotFound";
    public static final String PROBLEM_SLUGS_NOT_ALLOWED = "ProblemSetProblemSlugsNotAllowed";
    public static final String CONTEST_SLUGS_NOT_ALLOWED = "ContestSlugsNotAllowed";

    public static JudgelsApiException slugAlreadyExists(String slug) {
        Map<String, Object> args = new HashMap<>();
        args.put("slug", slug);
        return new JudgelsApiException(Status.BAD_REQUEST, SLUG_ALREADY_EXISTS, args);
    }

    public static JudgelsApiException archiveSlugNotFound(String archiveSlug) {
        Map<String, Object> args = new HashMap<>();
        args.put("archiveSlug", archiveSlug);
        return new JudgelsApiException(Status.BAD_REQUEST, ARCHIVE_SLUG_NOT_FOUND, args);
    }

    public static JudgelsApiException problemSlugsNotAllowed(Collection<String> slugs) {
        Map<String, Object> args = new HashMap<>();
        args.put("slugs", String.join(", ", slugs));
        return new JudgelsApiException(Status.BAD_REQUEST, PROBLEM_SLUGS_NOT_ALLOWED, args);
    }

    public static JudgelsApiException contestSlugsNotAllowed(Set<String> contestSlugs) {
        Map<String, Object> args = new HashMap<>();
        args.put("contestSlugs", contestSlugs.stream().collect(Collectors.joining(", ")));
        return new JudgelsApiException(Status.FORBIDDEN, CONTEST_SLUGS_NOT_ALLOWED, args);
    }
}
