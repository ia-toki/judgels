package judgels.api.training.course;

import jakarta.ws.rs.core.Response.Status;
import java.util.Collection;
import judgels.core.api.JudgelsApiException;

public class CourseErrors {
    private CourseErrors() {}

    public static final String SLUG_ALREADY_EXISTS = "CourseSlugAlreadyExists";
    public static final String CHAPTER_SLUGS_NOT_FOUND = "CourseChapterSlugsNotFound";

    public static JudgelsApiException slugAlreadyExists(String slug) {
        return new JudgelsApiException(
                Status.BAD_REQUEST,
                SLUG_ALREADY_EXISTS,
                "Course slug '" + slug + "' already exists.");
    }

    public static JudgelsApiException chapterSlugsNotFound(Collection<String> slugs) {
        return new JudgelsApiException(
                Status.BAD_REQUEST,
                CHAPTER_SLUGS_NOT_FOUND,
                "Chapters not found: " + String.join(", ", slugs));
    }
}
