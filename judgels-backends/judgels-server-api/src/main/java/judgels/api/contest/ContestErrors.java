package judgels.api.contest;

import jakarta.ws.rs.core.Response.Status;
import java.util.Collection;
import judgels.core.api.JudgelsApiException;

public class ContestErrors {
    private ContestErrors() {}

    public static final String SLUG_ALREADY_EXISTS = "ContestSlugAlreadyExists";
    public static final String PROBLEM_SLUGS_NOT_ALLOWED = "ContestProblemSlugsNotAllowed";
    public static final String CLARIFICATION_ALREADY_ANSWERED = "ClarificationAlreadyAnswered";

    public static JudgelsApiException slugAlreadyExists(String slug) {
        return new JudgelsApiException(
                Status.BAD_REQUEST,
                SLUG_ALREADY_EXISTS,
                "Contest slug '" + slug + "' already exists.");
    }

    public static JudgelsApiException problemSlugsNotAllowed(Collection<String> slugs) {
        return new JudgelsApiException(
                Status.BAD_REQUEST,
                PROBLEM_SLUGS_NOT_ALLOWED,
                "Problems not found or not allowed: " + String.join(", ", slugs));
    }

    public static JudgelsApiException clarificationAlreadyAnswered() {
        return new JudgelsApiException(
                Status.BAD_REQUEST,
                CLARIFICATION_ALREADY_ANSWERED,
                "The clarification has already been answered.");
    }
}
