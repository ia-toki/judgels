package judgels.submission.bundle;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import judgels.api.catalog.problem.bundle.Item;
import judgels.api.catalog.problem.bundle.ItemConfig;
import judgels.api.catalog.problem.bundle.ItemType;
import judgels.api.catalog.problem.bundle.ShortAnswerItemConfig;
import judgels.api.catalog.problem.bundle.StatementItemConfig;
import judgels.api.submission.bundle.Grading;
import judgels.api.submission.bundle.ItemVerdict;
import org.junit.jupiter.api.Test;

class ShortAnswerItemSubmissionGraderTests {
    private static final Item SUM_ITEM = createItem(1, 0, "123");
    private static final Item SQUARE_ROOT_ITEM = createItem(4, -1, ",*(2,-2)|(-2,2),*");
    private static final Item INVALID_REGEX_ITEM = createItem(1, -1, "(");
    private static final Item MANUAL_GRADING_ITEM = createItem(1, -1, "");
    private static final Item INVALID_CONFIG_ITEM = createItem(
            new StatementItemConfig.Builder().statement("test statement").build());

    @Test
    void accepted() {
        assertGrading(SUM_ITEM, "123", ItemVerdict.ACCEPTED, Optional.of(1.0));

        assertGrading(SQUARE_ROOT_ITEM, "2,-2", ItemVerdict.ACCEPTED, Optional.of(4.0));
        assertGrading(SQUARE_ROOT_ITEM, "-2,2", ItemVerdict.ACCEPTED, Optional.of(4.0));
        assertGrading(SQUARE_ROOT_ITEM, "-2,2,", ItemVerdict.ACCEPTED, Optional.of(4.0));
    }

    @Test
    void wrong_answer() {
        assertGrading(SUM_ITEM, "99", ItemVerdict.WRONG_ANSWER, Optional.of(0.0));
        assertGrading(SUM_ITEM, "124", ItemVerdict.WRONG_ANSWER, Optional.of(0.0));
        assertGrading(SUM_ITEM, "1234", ItemVerdict.WRONG_ANSWER, Optional.of(0.0));
        assertGrading(SUM_ITEM, "1123", ItemVerdict.WRONG_ANSWER, Optional.of(0.0));

        assertGrading(SQUARE_ROOT_ITEM, "2", ItemVerdict.WRONG_ANSWER, Optional.of(-1.0));
        assertGrading(SQUARE_ROOT_ITEM, "-2", ItemVerdict.WRONG_ANSWER, Optional.of(-1.0));
        assertGrading(SQUARE_ROOT_ITEM, "2,2", ItemVerdict.WRONG_ANSWER, Optional.of(-1.0));
        assertGrading(SQUARE_ROOT_ITEM, "2,", ItemVerdict.WRONG_ANSWER, Optional.of(-1.0));
        assertGrading(SQUARE_ROOT_ITEM, "-2,", ItemVerdict.WRONG_ANSWER, Optional.of(-1.0));
        assertGrading(SQUARE_ROOT_ITEM, "c", ItemVerdict.WRONG_ANSWER, Optional.of(-1.0));
    }

    @Test
    void internal_error() {
        assertGrading(INVALID_CONFIG_ITEM, "b", ItemVerdict.INTERNAL_ERROR, Optional.empty());
        assertGrading(INVALID_REGEX_ITEM, "b", ItemVerdict.INTERNAL_ERROR, Optional.empty());
    }

    @Test
    void pending_manual_grading() {
        assertGrading(MANUAL_GRADING_ITEM, "b", ItemVerdict.PENDING_MANUAL_GRADING, Optional.empty());
    }

    private static Item createItem(double score, double penalty, String gradingRegex) {
        return createItem(new ShortAnswerItemConfig.Builder()
                .statement("test statement")
                .score(score)
                .penalty(penalty)
                .inputValidationRegex(".*")
                .gradingRegex(gradingRegex)
                .build());
    }

    private static Item createItem(ItemConfig config) {
        return new Item.Builder()
                .jid("itemJid")
                .meta("1")
                .type(ItemType.SHORT_ANSWER)
                .config(config)
                .build();
    }

    private static void assertGrading(Item item, String answer, ItemVerdict verdict, Optional<Double> score) {
        Grading grading = new ShortAnswerItemSubmissionGrader().grade(item, answer);
        assertThat(grading.getVerdict()).isEqualTo(verdict);
        assertThat(grading.getScore()).isEqualTo(score);
    }
}
