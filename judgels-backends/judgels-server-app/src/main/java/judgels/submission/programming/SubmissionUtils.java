package judgels.submission.programming;

import static com.google.common.base.Preconditions.checkArgument;

import com.google.common.collect.Sets;
import jakarta.ws.rs.ForbiddenException;
import java.util.Set;
import judgels.api.catalog.problem.programming.ProblemSubmissionConfig;
import judgels.grading.api.LanguageRestriction;
import judgels.grading.api.OutputOnlyOverrides;
import judgels.grading.api.SubmissionSource;
import judgels.grading.languages.GradingLanguageRegistry;

public class SubmissionUtils {
    private SubmissionUtils() {}

    public static void checkAllSourceFilesPresent(SubmissionSource source, ProblemSubmissionConfig config) {
        Set<String> missingSourceFiles =
                Sets.difference(config.getSourceKeys().keySet(), source.getSubmissionFiles().keySet());
        checkArgument(missingSourceFiles.isEmpty(), "Missing source files: %s", missingSourceFiles);
    }

    public static void checkGradingLanguageAllowed(
            String gradingEngine,
            String gradingLanguage,
            LanguageRestriction restriction) {

        Set<String> knownLanguages = GradingLanguageRegistry.getInstance().getLanguages().keySet();
        checkArgument(knownLanguages.contains(gradingLanguage),
                "Unknown grading language: '%s'. Known: %s.", gradingLanguage, String.join(", ", knownLanguages));

        boolean allowed;
        if (gradingEngine.startsWith(OutputOnlyOverrides.KEY)) {
            allowed = gradingLanguage.startsWith(OutputOnlyOverrides.KEY);
        } else if (gradingLanguage.startsWith(OutputOnlyOverrides.KEY)) {
            allowed = gradingEngine.startsWith(OutputOnlyOverrides.KEY);
        } else {
            allowed = restriction.isAllowedAll() || restriction.getAllowedLanguages().contains(gradingLanguage);
        }

        if (!allowed) {
            throw new ForbiddenException("Grading language " + gradingLanguage + " is not allowed");
        }
    }
}
