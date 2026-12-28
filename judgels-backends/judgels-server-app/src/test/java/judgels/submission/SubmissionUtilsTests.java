package judgels.submission;

import static judgels.submission.programming.SubmissionUtils.checkGradingLanguageAllowed;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.ws.rs.ForbiddenException;
import java.util.Set;
import judgels.grading.api.LanguageRestriction;
import org.junit.jupiter.api.Test;

class SubmissionUtilsTests {
    @Test
    void check_grading_languages_allowed() {
        LanguageRestriction r0 = LanguageRestriction.noRestriction();
        LanguageRestriction r1 = LanguageRestriction.of(Set.of("Cpp11", "Pascal"));

        assertThatCode(() -> checkGradingLanguageAllowed("Batch", "Cpp11", r0))
                .doesNotThrowAnyException();
        assertThatCode(() -> checkGradingLanguageAllowed("Batch", "Pascal", r0))
                .doesNotThrowAnyException();
        assertThatCode(() -> checkGradingLanguageAllowed("Batch", "Cpp11", r1))
                .doesNotThrowAnyException();
        assertThatCode(() -> checkGradingLanguageAllowed("Batch", "Pascal", r1))
                .doesNotThrowAnyException();

        assertThatCode(() -> checkGradingLanguageAllowed("OutputOnly", "OutputOnly", r0))
                .doesNotThrowAnyException();
        assertThatCode(() -> checkGradingLanguageAllowed("OutputOnlyWithSubtasks", "OutputOnly", r1))
                .doesNotThrowAnyException();

        assertNotAllowed("Batch", "Python3", r1);
        assertNotAllowed("Batch", "OutputOnly", r0);
        assertNotAllowed("Batch", "OutputOnly", r1);
        assertNotAllowed("OutputOnly", "Cpp11", r0);
        assertNotAllowed("OutputOnly", "Cpp11", r1);
    }

    private static void assertNotAllowed(
            String gradingEngine,
            String gradingLanguage,
            LanguageRestriction restriction) {

        assertThatThrownBy(() -> checkGradingLanguageAllowed(gradingEngine, gradingLanguage, restriction))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("Grading language " + gradingLanguage + " is not allowed");
    }
}
