package judgels.submission.bundle;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import java.util.stream.Stream;
import judgels.api.catalog.problem.bundle.Item;
import judgels.api.catalog.problem.bundle.ItemConfig;
import judgels.api.catalog.problem.bundle.ItemType;
import judgels.api.catalog.problem.bundle.MultipleChoiceItemConfig;
import judgels.api.catalog.problem.bundle.StatementItemConfig;
import judgels.api.submission.bundle.Grading;
import judgels.api.submission.bundle.ItemVerdict;
import org.junit.jupiter.api.Test;

class MultipleChoiceItemSubmissionGraderTests {
    private static final Item ITEM = createItem("b");
    private static final Item NO_CORRECT_CHOICE_ITEM = createItem("");
    private static final Item INVALID_CONFIG_ITEM = createItem(
            new StatementItemConfig.Builder().statement("test statement").build());

    @Test
    void accepted() {
        assertGrading(ITEM, "b", ItemVerdict.ACCEPTED, Optional.of(4.0));
    }

    @Test
    void wrong_answer() {
        assertGrading(ITEM, "a", ItemVerdict.WRONG_ANSWER, Optional.of(-1.0));
        assertGrading(ITEM, "c", ItemVerdict.WRONG_ANSWER, Optional.of(-1.0));
        assertGrading(ITEM, "not one of the choices", ItemVerdict.WRONG_ANSWER, Optional.of(-1.0));
        assertGrading(ITEM, "", ItemVerdict.WRONG_ANSWER, Optional.of(-1.0));
    }

    @Test
    void internal_error() {
        assertGrading(INVALID_CONFIG_ITEM, "b", ItemVerdict.INTERNAL_ERROR, Optional.empty());
    }

    @Test
    void pending_manual_grading() {
        assertGrading(NO_CORRECT_CHOICE_ITEM, "b", ItemVerdict.PENDING_MANUAL_GRADING, Optional.empty());
    }

    private static Item createItem(String correctAlias) {
        return createItem(new MultipleChoiceItemConfig.Builder()
                .statement("test statement")
                .score(4)
                .penalty(-1)
                .choices(Stream.of("a", "b", "c", "d", "e")
                        .map(alias -> new MultipleChoiceItemConfig.Choice.Builder()
                                .alias(alias)
                                .content("choice " + alias)
                                .isCorrect(alias.equals(correctAlias))
                                .build())
                        .toList())
                .build());
    }

    private static Item createItem(ItemConfig config) {
        return new Item.Builder()
                .jid("itemJid")
                .meta("1")
                .type(ItemType.MULTIPLE_CHOICE)
                .config(config)
                .build();
    }

    private static void assertGrading(Item item, String answer, ItemVerdict verdict, Optional<Double> score) {
        Grading grading = new MultipleChoiceItemSubmissionGrader().grade(item, answer);
        assertThat(grading.getVerdict()).isEqualTo(verdict);
        assertThat(grading.getScore()).isEqualTo(score);
    }
}
