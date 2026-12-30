package judgels.submission.bundle;

import jakarta.inject.Inject;
import judgels.api.catalog.problem.bundle.ItemType;
import judgels.api.submission.bundle.ItemVerdict;

public class ItemSubmissionGraderRegistry {
    private static final MultipleChoiceItemSubmissionGrader MULTIPLE_CHOICE_ITEM_SUBMISSION_GRADER =
            new MultipleChoiceItemSubmissionGrader();
    private static final ShortAnswerItemSubmissionGrader SHORT_ANSWER_ITEM_SUBMISSION_GRADER =
            new ShortAnswerItemSubmissionGrader();
    private static final FixedVerdictItemSubmissionGrader MANUAL_ITEM_SUBMISSION_GRADER =
            new FixedVerdictItemSubmissionGrader(ItemVerdict.PENDING_MANUAL_GRADING);

    @Inject
    public ItemSubmissionGraderRegistry() {}

    public ItemSubmissionGrader get(ItemType itemType) {
        if (itemType == ItemType.MULTIPLE_CHOICE) {
            return MULTIPLE_CHOICE_ITEM_SUBMISSION_GRADER;
        } else if (itemType == ItemType.SHORT_ANSWER) {
            return SHORT_ANSWER_ITEM_SUBMISSION_GRADER;
        } else if (itemType == ItemType.ESSAY) {
            return MANUAL_ITEM_SUBMISSION_GRADER;
        }
        throw new IllegalArgumentException("An item of type " + itemType + " cannot be answered.");
    }
}
