package judgels.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;
import judgels.api.catalog.problem.Problem;
import judgels.api.catalog.problem.bundle.EssayItemConfig;
import judgels.api.catalog.problem.bundle.Item;
import judgels.api.catalog.problem.bundle.ItemConfig;
import judgels.api.catalog.problem.bundle.ItemType;
import judgels.api.catalog.problem.bundle.MultipleChoiceItemConfig;
import judgels.api.catalog.problem.bundle.ShortAnswerItemConfig;
import judgels.api.catalog.problem.bundle.StatementItemConfig;
import judgels.api.catalog.problem.bundle.item.ProblemItemCreateData;
import judgels.api.catalog.problem.bundle.item.ProblemItemUpdateData;
import judgels.client.ProblemItemClient;
import judgels.client.ProblemStatementClient;
import judgels.client.ProblemVersionClient;
import org.junit.jupiter.api.Test;

class ProblemItemApiIntegrationTests extends BaseCatalogApiIntegrationTests {
    private final ProblemItemClient itemClient = createClient(ProblemItemClient.class);
    private final ProblemStatementClient statementClient = createClient(ProblemStatementClient.class);
    private final ProblemVersionClient versionClient = createClient(ProblemVersionClient.class);

    @Test
    void create_update_get_items() {
        String problemJid = createBundleProblem(ADMIN, "problem").getJid();

        assertThat(itemClient.getItems(adminToken, problemJid, null).getData()).isEmpty();
        assertThat(versionClient.hasVersionLocalChanges(adminToken, problemJid)).isFalse();

        Item statement = itemClient.createItem(adminToken, problemJid, itemCreateData(ItemType.STATEMENT));
        Item multipleChoice = itemClient.createItem(adminToken, problemJid, itemCreateData(ItemType.MULTIPLE_CHOICE));
        Item shortAnswer = itemClient.createItem(adminToken, problemJid, itemCreateData(ItemType.SHORT_ANSWER));
        Item essay = itemClient.createItem(adminToken, problemJid, itemCreateData(ItemType.ESSAY));

        // A statement item is not numbered.
        assertThat(statement.getNumber()).isEmpty();
        assertThat(statement.getMeta()).isEmpty();
        assertThat(statement.getConfig()).isEqualTo(new StatementItemConfig.Builder().statement("").build());
        assertThat(multipleChoice.getNumber()).contains(1);
        assertThat(((MultipleChoiceItemConfig) multipleChoice.getConfig()).getChoices())
                .extracting(MultipleChoiceItemConfig.Choice::getAlias)
                .containsExactly("a", "b", "c", "d", "e");
        assertThat(shortAnswer.getNumber()).contains(2);
        assertThat(essay.getNumber()).contains(3);

        assertThat(itemClient.getItems(adminToken, problemJid, null).getData())
                .containsExactly(statement, multipleChoice, shortAnswer, essay);
        assertThat(versionClient.hasVersionLocalChanges(adminToken, problemJid)).isTrue();

        MultipleChoiceItemConfig multipleChoiceConfig = new MultipleChoiceItemConfig.Builder()
                .statement("<p>What is 1 + 1?</p>")
                .score(4)
                .penalty(-1)
                .addChoices(
                        new MultipleChoiceItemConfig.Choice.Builder().alias("a").content("1").isCorrect(false).build(),
                        new MultipleChoiceItemConfig.Choice.Builder().alias("b").content("2").isCorrect(true).build())
                .build();
        itemClient.updateItem(
                adminToken,
                problemJid,
                multipleChoice.getJid(),
                "en-US",
                itemUpdateData(ItemType.MULTIPLE_CHOICE, "addition", multipleChoiceConfig));

        ShortAnswerItemConfig shortAnswerConfig = new ShortAnswerItemConfig.Builder()
                .statement("<p>What is 2 + 2?</p>")
                .score(2)
                .penalty(0)
                .inputValidationRegex("\\d+")
                .gradingRegex("4")
                .build();
        itemClient.updateItem(
                adminToken,
                problemJid,
                shortAnswer.getJid(),
                "en-US",
                itemUpdateData(ItemType.SHORT_ANSWER, "", shortAnswerConfig));

        EssayItemConfig essayConfig = new EssayItemConfig.Builder().statement("<p>Explain.</p>").score(10).build();
        itemClient.updateItem(
                adminToken, problemJid, essay.getJid(), "en-US", itemUpdateData(ItemType.ESSAY, "", essayConfig));

        assertThat(itemClient.getItem(adminToken, problemJid, multipleChoice.getJid(), null))
                .isEqualTo(new Item.Builder()
                        .from(multipleChoice)
                        .meta("addition")
                        .config(multipleChoiceConfig)
                        .build());
        assertThat(itemClient.getItems(adminToken, problemJid, "en-US").getData())
                .extracting(Item::getConfig)
                .containsExactly(statement.getConfig(), multipleChoiceConfig, shortAnswerConfig, essayConfig);
    }

    @Test
    void update_items__in_another_language() {
        String problemJid = createBundleProblem(ADMIN, "problem").getJid();

        Item essay = itemClient.createItem(adminToken, problemJid, itemCreateData(ItemType.ESSAY));
        EssayItemConfig config = new EssayItemConfig.Builder().statement("<p>Explain.</p>").score(10).build();
        itemClient.updateItem(
                adminToken, problemJid, essay.getJid(), "en-US", itemUpdateData(ItemType.ESSAY, "essay", config));

        // A language without its own config falls back to the default language's.
        statementClient.addStatementLanguage(adminToken, problemJid, "id-ID");
        assertThat(itemClient.getItem(adminToken, problemJid, essay.getJid(), "id-ID").getConfig()).isEqualTo(config);

        EssayItemConfig idConfig = new EssayItemConfig.Builder().statement("<p>Jelaskan.</p>").score(10).build();
        itemClient.updateItem(
                adminToken, problemJid, essay.getJid(), "id-ID", itemUpdateData(ItemType.ESSAY, "essay", idConfig));

        assertThat(itemClient.getItem(adminToken, problemJid, essay.getJid(), "id-ID").getConfig()).isEqualTo(idConfig);
        assertThat(itemClient.getItem(adminToken, problemJid, essay.getJid(), "en-US").getConfig()).isEqualTo(config);
        assertThat(itemClient.getItems(adminToken, problemJid, "id-ID").getData())
                .extracting(Item::getConfig)
                .containsExactly(idConfig);
        assertThat(itemClient.getItems(adminToken, problemJid, null).getData())
                .extracting(Item::getConfig)
                .containsExactly(config);
    }

    @Test
    void move_delete_items() {
        String problemJid = createBundleProblem(ADMIN, "problem").getJid();

        String item1Jid = itemClient.createItem(adminToken, problemJid, itemCreateData(ItemType.ESSAY)).getJid();
        String item2Jid = itemClient.createItem(adminToken, problemJid, itemCreateData(ItemType.STATEMENT)).getJid();
        String item3Jid = itemClient.createItem(adminToken, problemJid, itemCreateData(ItemType.SHORT_ANSWER)).getJid();

        itemClient.moveItemUp(adminToken, problemJid, item3Jid);
        assertThat(itemClient.getItems(adminToken, problemJid, null).getData())
                .extracting(Item::getJid)
                .containsExactly(item1Jid, item3Jid, item2Jid);

        itemClient.moveItemDown(adminToken, problemJid, item1Jid);
        assertThat(itemClient.getItems(adminToken, problemJid, null).getData())
                .extracting(Item::getJid)
                .containsExactly(item3Jid, item1Jid, item2Jid);

        // The items are renumbered in their new order.
        assertThat(itemClient.getItem(adminToken, problemJid, item3Jid, null).getNumber()).contains(1);
        assertThat(itemClient.getItem(adminToken, problemJid, item1Jid, null).getNumber()).contains(2);

        // The first item stays first, and the last item stays last.
        itemClient.moveItemUp(adminToken, problemJid, item3Jid);
        itemClient.moveItemDown(adminToken, problemJid, item2Jid);
        assertThat(itemClient.getItems(adminToken, problemJid, null).getData())
                .extracting(Item::getJid)
                .containsExactly(item3Jid, item1Jid, item2Jid);

        itemClient.deleteItem(adminToken, problemJid, item3Jid);
        assertThat(itemClient.getItems(adminToken, problemJid, null).getData())
                .extracting(Item::getJid)
                .containsExactly(item1Jid, item2Jid);
        assertThat(itemClient.getItem(adminToken, problemJid, item1Jid, null).getNumber()).contains(1);

        assertNotFound(() -> itemClient.moveItemUp(adminToken, problemJid, item3Jid))
                .hasMessageContaining("Item '" + item3Jid + "' not found.");
        assertNotFound(() -> itemClient.moveItemDown(adminToken, problemJid, item3Jid))
                .hasMessageContaining("Item '" + item3Jid + "' not found.");
        assertNotFound(() -> itemClient.deleteItem(adminToken, problemJid, item3Jid))
                .hasMessageContaining("Item '" + item3Jid + "' not found.");
    }

    @Test
    void update_get_items__bad_request() {
        String problemJid = createBundleProblem(ADMIN, "problem").getJid();
        String choiceJid = itemClient
                .createItem(adminToken, problemJid, itemCreateData(ItemType.MULTIPLE_CHOICE)).getJid();
        String shortAnswerJid = itemClient
                .createItem(adminToken, problemJid, itemCreateData(ItemType.SHORT_ANSWER)).getJid();
        String essayJid = itemClient.createItem(adminToken, problemJid, itemCreateData(ItemType.ESSAY)).getJid();
        List<Item> items = itemClient.getItems(adminToken, problemJid, null).getData();

        // The config is of another type.
        assertBadRequest(() -> itemClient.updateItem(
                adminToken,
                problemJid,
                choiceJid,
                "en-US",
                itemUpdateData(ItemType.ESSAY, "", essayConfig(10))))
                .hasMessageContaining("The type of the item is MULTIPLE_CHOICE, not ESSAY.");

        // Two choices share an alias.
        assertBadRequest(() -> itemClient.updateItem(
                adminToken,
                problemJid,
                choiceJid,
                "en-US",
                itemUpdateData(ItemType.MULTIPLE_CHOICE, "", new MultipleChoiceItemConfig.Builder()
                        .from(multipleChoiceConfig(4, -1, "a"))
                        .addChoices(new MultipleChoiceItemConfig.Choice.Builder().alias("a").content("3").build())
                        .build())))
                .hasMessageContaining("More than one choice has the alias 'a'.");

        // The regex does not compile.
        assertBadRequest(() -> itemClient.updateItem(
                adminToken,
                problemJid,
                shortAnswerJid,
                "en-US",
                itemUpdateData(ItemType.SHORT_ANSWER, "", new ShortAnswerItemConfig.Builder()
                        .from(shortAnswerConfig(4, -1, "123"))
                        .gradingRegex(Optional.of("("))
                        .build())))
                .hasMessageContaining("Invalid regex: '('.");

        assertBadRequest(() -> itemClient.getItems(adminToken, problemJid, "id-ID"))
                .hasMessageContaining("Language 'id-ID' is not enabled. Enabled: en-US.");
        assertBadRequest(() -> itemClient.getItem(adminToken, problemJid, essayJid, "id-ID"))
                .hasMessageContaining("Language 'id-ID' is not enabled. Enabled: en-US.");
        assertBadRequest(() -> itemClient.updateItem(
                adminToken,
                problemJid,
                essayJid,
                "id-ID",
                itemUpdateData(ItemType.ESSAY, "", essayConfig(10))))
                .hasMessageContaining("Language 'id-ID' is not enabled. Enabled: en-US.");

        assertThat(itemClient.getItems(adminToken, problemJid, null).getData()).isEqualTo(items);
    }

    @Test
    void create_update_get_items__not_found() {
        String problemJid = createBundleProblem(ADMIN, "problem").getJid();

        assertNotFound(() -> itemClient.getItem(adminToken, problemJid, "bogus", null))
                .hasMessageContaining("Item 'bogus' not found.");
        assertNotFound(() -> itemClient.updateItem(
                adminToken,
                problemJid,
                "bogus",
                "en-US",
                itemUpdateData(ItemType.ESSAY, "", essayConfig(10))))
                .hasMessageContaining("Item 'bogus' not found.");

        Problem programmingProblem = createProblem(ADMIN, "programming-problem");
        assertNotFound(() -> itemClient.getItems(adminToken, programmingProblem.getJid(), null))
                .hasMessageContaining("The problem is not a bundle problem.");
        assertNotFound(() -> itemClient.createItem(
                adminToken, programmingProblem.getJid(), itemCreateData(ItemType.ESSAY)))
                .hasMessageContaining("The problem is not a bundle problem.");

        assertThat(versionClient.hasVersionLocalChanges(adminToken, problemJid)).isFalse();
        assertThat(versionClient.hasVersionLocalChanges(adminToken, programmingProblem.getJid())).isFalse();
    }

    @Test
    void create_update_get_move_delete_items__access() {
        String problemJid = createBundleProblem(ADMIN, "problem").getJid();
        String itemJid = itemClient.createItem(adminToken, problemJid, itemCreateData(ItemType.ESSAY)).getJid();

        assertAccess(
                token -> itemClient.getItems(token, problemJid, null),
                token -> itemClient.getItem(token, problemJid, itemJid, null),
                token -> itemClient.createItem(token, problemJid, itemCreateData(ItemType.ESSAY)),
                token -> itemClient.updateItem(
                        token, problemJid, itemJid, "en-US", itemUpdateData(ItemType.ESSAY, "", essayConfig(10))),
                token -> itemClient.moveItemUp(token, problemJid, itemJid),
                token -> itemClient.moveItemDown(token, problemJid, itemJid),
                token -> itemClient.deleteItem(token, problemJid, itemJid))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN);
    }

    private static ProblemItemCreateData itemCreateData(ItemType type) {
        return new ProblemItemCreateData.Builder().type(type).build();
    }

    private static ProblemItemUpdateData itemUpdateData(ItemType type, String meta, ItemConfig config) {
        return new ProblemItemUpdateData.Builder().type(type).meta(meta).config(config).build();
    }
}
