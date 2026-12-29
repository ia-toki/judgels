package judgels.training.chapter;

import jakarta.ws.rs.core.Response.Status;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import judgels.api.catalog.problem.ProblemType;
import judgels.core.api.JudgelsApiException;

public class ChapterErrors {
    private ChapterErrors() {}

    public static final String SLUG_ALREADY_EXISTS = "ChapterSlugAlreadyExists";
    public static final String LESSON_SLUGS_NOT_ALLOWED = "ChapterLessonSlugsNotAllowed";
    public static final String PROBLEM_SLUGS_NOT_ALLOWED = "ChapterProblemSlugsNotAllowed";
    public static final String PROBLEM_SLUGS_ALREADY_USED = "ChapterProblemSlugsAlreadyUsed";
    public static final String WRONG_PROBLEM_TYPE = "WrongProblemType";

    public static JudgelsApiException slugAlreadyExists(String slug) {
        Map<String, Object> args = new HashMap<>();
        args.put("slug", slug);
        return new JudgelsApiException(Status.BAD_REQUEST, SLUG_ALREADY_EXISTS, args);
    }

    public static JudgelsApiException lessonSlugsNotAllowed(Collection<String> slugs) {
        Map<String, Object> args = new HashMap<>();
        args.put("slugs", String.join(", ", slugs));
        return new JudgelsApiException(Status.BAD_REQUEST, LESSON_SLUGS_NOT_ALLOWED, args);
    }

    public static JudgelsApiException problemSlugsNotAllowed(Collection<String> slugs) {
        Map<String, Object> args = new HashMap<>();
        args.put("slugs", String.join(", ", slugs));
        return new JudgelsApiException(Status.BAD_REQUEST, PROBLEM_SLUGS_NOT_ALLOWED, args);
    }

    public static JudgelsApiException problemSlugsAlreadyUsed(Collection<String> slugs) {
        Map<String, Object> args = new HashMap<>();
        args.put("slugs", String.join(", ", slugs));
        return new JudgelsApiException(Status.BAD_REQUEST, PROBLEM_SLUGS_ALREADY_USED, args);
    }

    public static JudgelsApiException wrongProblemType(ProblemType problemType) {
        Map<String, Object> args = new HashMap<>();
        args.put("problemType", problemType);
        return new JudgelsApiException(Status.BAD_REQUEST, WRONG_PROBLEM_TYPE, args);
    }
}
