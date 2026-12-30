package judgels.training.chapter;

import jakarta.ws.rs.core.Response.Status;
import java.util.Collection;
import judgels.core.api.JudgelsApiException;

public class ChapterErrors {
    private ChapterErrors() {}

    public static final String SLUG_ALREADY_EXISTS = "ChapterSlugAlreadyExists";
    public static final String LESSON_SLUGS_NOT_ALLOWED = "ChapterLessonSlugsNotAllowed";
    public static final String PROBLEM_SLUGS_NOT_ALLOWED = "ChapterProblemSlugsNotAllowed";
    public static final String PROBLEM_SLUGS_ALREADY_USED = "ChapterProblemSlugsAlreadyUsed";

    public static JudgelsApiException slugAlreadyExists(String slug) {
        return new JudgelsApiException(
                Status.BAD_REQUEST,
                SLUG_ALREADY_EXISTS,
                "Chapter slug '" + slug + "' already exists.");
    }

    public static JudgelsApiException lessonSlugsNotAllowed(Collection<String> slugs) {
        return new JudgelsApiException(
                Status.BAD_REQUEST,
                LESSON_SLUGS_NOT_ALLOWED,
                "Lessons not found or not allowed: " + String.join(", ", slugs));
    }

    public static JudgelsApiException problemSlugsNotAllowed(Collection<String> slugs) {
        return new JudgelsApiException(
                Status.BAD_REQUEST,
                PROBLEM_SLUGS_NOT_ALLOWED,
                "Problems not found or not allowed: " + String.join(", ", slugs));
    }

    public static JudgelsApiException problemSlugsAlreadyUsed(Collection<String> slugs) {
        return new JudgelsApiException(
                Status.BAD_REQUEST,
                PROBLEM_SLUGS_ALREADY_USED,
                "Problems already in another chapter: " + String.join(", ", slugs));
    }
}
