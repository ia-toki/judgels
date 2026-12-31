package judgels.api;

import static judgels.api.contest.module.ContestModuleType.REGISTRATION;
import static judgels.api.contest.module.ContestModuleType.VIRTUAL;
import static judgels.api.contest.problem.ContestProblemStatus.CLOSED;
import static judgels.api.contest.problem.ContestProblemStatus.OPEN;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import judgels.api.catalog.problem.Problem;
import judgels.api.catalog.problem.ProblemStatement;
import judgels.api.catalog.problem.bundle.EssayItemConfig;
import judgels.api.catalog.problem.bundle.Item;
import judgels.api.catalog.problem.bundle.ItemType;
import judgels.api.catalog.problem.bundle.MultipleChoiceItemConfig;
import judgels.api.catalog.problem.bundle.ShortAnswerItemConfig;
import judgels.api.catalog.problem.bundle.StatementItemConfig;
import judgels.api.catalog.problem.programming.ProblemLimits;
import judgels.api.catalog.problem.programming.ProblemSubmissionConfig;
import judgels.api.catalog.problem.programming.ProblemWorksheet;
import judgels.api.contest.Contest;
import judgels.api.contest.ContestErrors;
import judgels.api.contest.module.ContestModulesConfig;
import judgels.api.contest.module.VirtualModuleConfig;
import judgels.api.contest.problem.ContestProblem;
import judgels.api.contest.problem.ContestProblemData;
import judgels.api.contest.problem.programming.ContestProblemWorksheet;
import judgels.api.contest.supervisor.SupervisorManagementPermission;
import judgels.grading.api.LanguageRestriction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ContestProblemApiIntegrationTests extends BaseContestApiIntegrationTests {
    private Contest contest;

    @BeforeEach
    void before() {
        contest = buildContestWithRoles()
                .begun()
                .supervisorWithManagementPermissions(SUPERVISOR_A, SupervisorManagementPermission.PROBLEM)
                .supervisors(SUPERVISOR_B)
                .modules(REGISTRATION)
                .build();
    }

    @Test
    void set_get_problems() {
        problemClient.setProblems(managerToken, contest.getJid(), List.of(
                new ContestProblemData.Builder()
                        .alias("A")
                        .slug(PROBLEM_1_SLUG)
                        .status(OPEN)
                        .build()));

        problemClient.setProblems(managerToken, contest.getJid(), List.of(
                new ContestProblemData.Builder()
                        .alias("A")
                        .slug(PROBLEM_1_SLUG)
                        .status(OPEN)
                        .submissionsLimit(10)
                        .points(11)
                        .build(),
                new ContestProblemData.Builder()
                        .alias("C")
                        .slug(PROBLEM_2_SLUG)
                        .status(CLOSED)
                        .points(23)
                        .build(),
                new ContestProblemData.Builder()
                        .alias("D")
                        .slug(PROBLEM_3_SLUG)
                        .status(OPEN)
                        .build()));

        for (String username : List.of(ADMIN, MANAGER, SUPERVISOR_A, SUPERVISOR_B, CONTESTANT, USER, GUEST)) {
            var response = problemClient.getProblems(tokenOf(username), contest.getJid());
            assertThat(response.getData()).as(username).containsExactly(
                    new ContestProblem.Builder()
                            .alias("A")
                            .problemJid(problem1.getJid())
                            .status(OPEN)
                            .submissionsLimit(10)
                            .points(11)
                            .build(),
                    new ContestProblem.Builder()
                            .alias("C")
                            .problemJid(problem2.getJid())
                            .status(CLOSED)
                            .points(23)
                            .build(),
                    new ContestProblem.Builder()
                            .alias("D")
                            .problemJid(problem3.getJid())
                            .status(OPEN)
                            .build());
            assertThat(response.getProblemsMap().get(problem1.getJid()).getSlug()).as(username)
                    .contains(PROBLEM_1_SLUG);
            assertThat(response.getTotalSubmissionsMap()).as(username)
                    .containsOnlyKeys(problem1.getJid(), problem2.getJid(), problem3.getJid());
            assertThat(response.getConfig().getCanManage()).as(username)
                    .isEqualTo(Set.of(ADMIN, MANAGER, SUPERVISOR_A).contains(username));
        }
    }

    @Test
    void get_programming_problem_worksheet() {
        updateProblemStatement(MANAGER, problem1,
                "Problem 1",
                "Statement 1. <img src=\"render/image.png\"/>");

        problemClient.setProblems(managerToken, contest.getJid(), List.of(
                new ContestProblemData.Builder()
                        .alias("A")
                        .slug(PROBLEM_1_SLUG)
                        .status(OPEN)
                        .submissionsLimit(10)
                        .points(11)
                        .build()));

        ContestProblemWorksheet worksheet = problemClient.getProgrammingProblemWorksheet(
                contestantToken,
                contest.getJid(),
                "A");
        assertThat(worksheet)
                .usingRecursiveComparison()
                .ignoringFieldsOfTypes(Instant.class)
                .isEqualTo(new ContestProblemWorksheet.Builder()
                .defaultLanguage("en")
                .languages(Set.of("en"))
                .problem(new ContestProblem.Builder()
                        .alias("A")
                        .problemJid(problem1.getJid())
                        .status(OPEN)
                        .submissionsLimit(10)
                        .points(11)
                        .build())
                .totalSubmissions(0)
                .worksheet(new ProblemWorksheet.Builder()
                        .statement(new ProblemStatement.Builder()
                                .title("Problem 1")
                                .text("Statement 1. <img src=\"" + getRenderUrl(problem1, "image.png") + "\"/>")
                                .build())
                        .limits(new ProblemLimits.Builder()
                                .timeLimit(2000)
                                .memoryLimit(262144)
                                .build())
                        .submissionConfig(new ProblemSubmissionConfig.Builder()
                                .sourceKeys(Map.of("source", "Source code"))
                                .gradingEngine("Batch")
                                .gradingLanguageRestriction(LanguageRestriction.noRestriction())
                                .gradingLastUpdateTime(Instant.now()) // ignored
                                .build())
                        .reasonNotAllowedToSubmit(Optional.empty())
                        .build())
                .build());
    }

    @Test
    void get_bundle_problem_worksheet() {
        updateProblemStatement(MANAGER, problem3,
                "Problem 3",
                "Statement 3. <img src=\"render/image.png\"/>");

        String item1Jid = createBundleProblemItem(
                MANAGER,
                problem3,
                ItemType.STATEMENT,
                "1-2",
                new StatementItemConfig.Builder()
                        .statement("<p>STATEMENT 1-2</p> <img src=\"render/statement.png\"/>")
                        .build());

        String item2Jid = createBundleProblemItem(
                MANAGER,
                problem3,
                ItemType.MULTIPLE_CHOICE,
                "1",
                new MultipleChoiceItemConfig.Builder()
                        .statement("<p>QUESTION 1</p>")
                        .score(1)
                        .penalty(0)
                        .addChoices(
                                new MultipleChoiceItemConfig.Choice.Builder()
                                        .alias("a")
                                        .content("answer a <img src=\"render/a.png\"/>")
                                        .isCorrect(false)
                                        .build(),
                                new MultipleChoiceItemConfig.Choice.Builder()
                                        .alias("b")
                                        .content("answer b")
                                        .isCorrect(false)
                                        .build())
                        .build());

        String item3Jid = createBundleProblemItem(
                MANAGER,
                problem3,
                ItemType.MULTIPLE_CHOICE,
                "2",
                new MultipleChoiceItemConfig.Builder()
                        .statement("<p>QUESTION 2</p>")
                        .score(4)
                        .penalty(-1)
                        .addChoices(
                                new MultipleChoiceItemConfig.Choice.Builder()
                                        .alias("a")
                                        .content("answer a")
                                        .isCorrect(false)
                                        .build(),
                                new MultipleChoiceItemConfig.Choice.Builder()
                                        .alias("b")
                                        .content("answer b")
                                        .isCorrect(false)
                                        .build())
                        .build());

        String item4Jid = createBundleProblemItem(
                MANAGER,
                problem3,
                ItemType.SHORT_ANSWER,
                "3",
                new ShortAnswerItemConfig.Builder()
                        .statement("<p>QUESTION 3</p>")
                        .score(4)
                        .penalty(-1)
                        .inputValidationRegex("\\d+")
                        .gradingRegex("123")
                        .build());

        String item5Jid = createBundleProblemItem(MANAGER, problem3, ItemType.ESSAY, "4", new EssayItemConfig.Builder()
                .statement("<p>QUESTION 4</p>")
                .score(12)
                .build());

        commitProblem(MANAGER, problem3, "Add items");

        problemClient.setProblems(managerToken, contest.getJid(), List.of(
                new ContestProblemData.Builder()
                        .alias("D")
                        .slug(PROBLEM_3_SLUG)
                        .status(OPEN)
                        .build()));

        judgels.api.contest.problem.bundle.ContestProblemWorksheet worksheet =
                problemClient.getBundleProblemWorksheet(
                        contestantToken,
                        contest.getJid(),
                        "D");

        assertThat(worksheet).isEqualTo(
                new judgels.api.contest.problem.bundle.ContestProblemWorksheet.Builder()
                        .defaultLanguage("en")
                        .languages(Set.of("en"))
                        .problem(new ContestProblem.Builder()
                                .alias("D")
                                .problemJid(problem3.getJid())
                                .status(OPEN)
                                .build())
                        .totalSubmissions(0)
                        .worksheet(new judgels.api.catalog.problem.bundle.ProblemWorksheet.Builder()
                                .statement(new ProblemStatement.Builder()
                                        .title("Problem 3")
                                        .text("Statement 3. <img src=\"" + getRenderUrl(problem3, "image.png") + "\"/>")
                                        .build())
                                .addItems(
                                        new Item.Builder()
                                                .jid(item1Jid)
                                                .type(ItemType.STATEMENT)
                                                .meta("1-2")
                                                .config(new StatementItemConfig.Builder()
                                                        .statement("<p>STATEMENT 1-2</p> <img src=\""
                                                                + getRenderUrl(problem3, "statement.png") + "\"/>")
                                                        .build())
                                                .build(),
                                        new Item.Builder()
                                                .jid(item2Jid)
                                                .type(ItemType.MULTIPLE_CHOICE)
                                                .number(1)
                                                .meta("1")
                                                .config(new MultipleChoiceItemConfig.Builder()
                                                        .statement("<p>QUESTION 1</p>")
                                                        .score(1)
                                                        .penalty(0)
                                                        .addChoices(
                                                                new MultipleChoiceItemConfig.Choice.Builder()
                                                                        .alias("a")
                                                                        .content("answer a <img src=\""
                                                                                + getRenderUrl(problem3, "a.png") + "\"/>")
                                                                        .build(),
                                                                new MultipleChoiceItemConfig.Choice.Builder()
                                                                        .alias("b")
                                                                        .content("answer b")
                                                                        .build()
                                                        )
                                                        .build())
                                                .build(),
                                        new Item.Builder()
                                                .jid(item3Jid)
                                                .type(ItemType.MULTIPLE_CHOICE)
                                                .number(2)
                                                .meta("2")
                                                .config(new MultipleChoiceItemConfig.Builder()
                                                        .statement("<p>QUESTION 2</p>")
                                                        .score(4.0)
                                                        .penalty(-1.0)
                                                        .addChoices(
                                                                new MultipleChoiceItemConfig.Choice.Builder()
                                                                        .alias("a")
                                                                        .content("answer a")
                                                                        .build(),
                                                                new MultipleChoiceItemConfig.Choice.Builder()
                                                                        .alias("b")
                                                                        .content("answer b")
                                                                        .build()
                                                        )
                                                        .build())
                                                .build(),
                                        new Item.Builder()
                                                .jid(item4Jid)
                                                .type(ItemType.SHORT_ANSWER)
                                                .number(3)
                                                .meta("3")
                                                .config(new ShortAnswerItemConfig.Builder()
                                                        .statement("<p>QUESTION 3</p>")
                                                        .score(4.0)
                                                        .penalty(-1.0)
                                                        .inputValidationRegex("\\d+")
                                                        .build())
                                                .build(),
                                        new Item.Builder()
                                                .jid(item5Jid)
                                                .type(ItemType.ESSAY)
                                                .number(4)
                                                .meta("4")
                                                .config(new EssayItemConfig.Builder()
                                                        .statement("<p>QUESTION 4</p>")
                                                        .score(12.0)
                                                        .build())
                                                .build()
                                )
                                .reasonNotAllowedToSubmit(Optional.empty())
                                .build())
                        .build());
    }

    @Test
    void set_problems__bad_request() {
        List<ContestProblemData> data = List.of(
                new ContestProblemData.Builder()
                        .alias("A")
                        .slug(PROBLEM_1_SLUG)
                        .status(OPEN)
                        .build(),
                new ContestProblemData.Builder()
                        .alias("B")
                        .slug("bogus")
                        .status(OPEN)
                        .points(11)
                        .build());

        assertBadRequest(() -> problemClient.setProblems(managerToken, contest.getJid(), data))
                .hasFieldOrPropertyWithValue("type", ContestErrors.PROBLEM_SLUGS_NOT_ALLOWED)
                .hasMessageContaining("Problems not found or not allowed: bogus");

        assertBadRequest(() -> problemClient.setProblems(managerToken, contest.getJid(), List.of(
                new ContestProblemData.Builder().alias("").slug(PROBLEM_1_SLUG).status(OPEN).build())))
                .hasMessageContaining("Invalid alias: ''");

        assertThat(problemClient.getProblems(managerToken, contest.getJid()).getData()).isEmpty();
    }

    @Test
    void get_problems__forbidden__virtual() {
        contest = createUpcomingContest();
        AccessAssert getProblems = assertAccessToGetProblems();

        enableModule(contest, VIRTUAL, new ContestModulesConfig.Builder()
                .virtual(new VirtualModuleConfig.Builder().virtualDuration(Duration.ofHours(2)).build())
                .build());
        getProblems.forbidden(CONTESTANT);

        beginContest(contest);
        getProblems.forbidden(CONTESTANT);

        contestClient.startVirtualContest(contestantToken, contest.getJid());
        getProblems.permitted(CONTESTANT);

        contestClient.resetVirtualContest(managerToken, contest.getJid());
        getProblems.forbidden(CONTESTANT);

        endContest(contest);
        getProblems.permitted(CONTESTANT);
    }

    @Test
    void set_problems__access() {
        assertAccess(token -> problemClient.setProblems(token, contest.getJid(), List.of()))
                .unauthorized(GUEST)
                .forbidden(SUPERVISOR_B, CONTESTANT, USER)
                .permitted(ADMIN, MANAGER, SUPERVISOR_A);
    }

    @Test
    void get_problems__access() {
        contest = createUpcomingContest();
        AccessAssert getProblems = assertAccessToGetProblems();

        getProblems
                .forbidden(SUPERVISOR_B, CONTESTANT, USER, GUEST)
                .permitted(ADMIN, MANAGER, SUPERVISOR_A);

        beginContest(contest);
        getProblems
                .forbidden(USER, GUEST)
                .permitted(ADMIN, MANAGER, SUPERVISOR_A, SUPERVISOR_B, CONTESTANT);

        enableModule(contest, REGISTRATION);
        getProblems.permitted(USER, GUEST);
        disableModule(contest, REGISTRATION);

        endContest(contest);
        getProblems
                .forbidden(USER, GUEST)
                .permitted(ADMIN, MANAGER, SUPERVISOR_A, SUPERVISOR_B, CONTESTANT);

        enableModule(contest, REGISTRATION);
        getProblems.permitted(USER, GUEST);
    }

    private static String getRenderUrl(Problem problem, String filename) {
        return getLocalUrl() + "/api/v2/problems/" + problem.getJid() + "/render/" + filename;
    }

    private AccessAssert assertAccessToGetProblems() {
        return assertAccess(
                token -> problemClient.getProblems(token, contest.getJid()),
                token -> problemClient.getProgrammingProblemWorksheet(token, contest.getJid(), "A"));
    }

    private Contest createUpcomingContest() {
        return buildContestWithRoles()
                .supervisorWithManagementPermissions(SUPERVISOR_A, SupervisorManagementPermission.PROBLEM)
                .supervisors(SUPERVISOR_B)
                .problems("A", PROBLEM_1_SLUG)
                .build();
    }
}
