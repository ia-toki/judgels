package judgels.api;

import static judgels.api.catalog.lesson.LessonErrors.SLUG_ALREADY_EXISTS;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import judgels.api.catalog.lesson.Lesson;
import judgels.api.catalog.lesson.LessonCreateData;
import judgels.api.catalog.lesson.LessonUpdateData;
import judgels.api.user.User;
import judgels.api.user.role.UserRole;
import judgels.client.LessonClient;
import judgels.client.LessonClient.GetLessonsParams;
import judgels.client.UserRoleClient;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class LessonApiIntegrationTests extends BaseCatalogApiIntegrationTests {
    private static final String AUTHOR = "author";

    private final LessonClient lessonClient = createClient(LessonClient.class);
    private final UserRoleClient roleClient = createClient(UserRoleClient.class);

    private static User author;

    @BeforeAll
    static void beforeAll() {
        author = createUser(AUTHOR);
        getToken(author);
    }

    @Test
    void create_update_get_lesson() {
        Lesson lesson = lessonClient.createLesson(adminToken, new LessonCreateData.Builder()
                .slug("lesson-a")
                .additionalNote("This is lesson A")
                .initialLanguage("en-US")
                .build());
        assertThat(lesson.getSlug()).isEqualTo("lesson-a");
        assertThat(lesson.getAdditionalNote()).isEqualTo("This is lesson A");
        assertThat(lesson.getAuthorJid()).isEqualTo(admin.getJid());
        assertThat(lessonClient.getLesson(adminToken, lesson.getJid())).isEqualTo(lesson);

        lesson = lessonClient.updateLesson(adminToken, lesson.getJid(), new LessonUpdateData.Builder()
                .slug("lesson-new")
                .additionalNote("This is a new lesson")
                .build());
        assertThat(lesson.getSlug()).isEqualTo("lesson-new");
        assertThat(lesson.getAdditionalNote()).isEqualTo("This is a new lesson");
        assertThat(lessonClient.getLesson(adminToken, lesson.getJid())).isEqualTo(lesson);
        assertThat(lessonClient.getLessonBySlug(adminToken, "lesson-new")).isEqualTo(lesson);
        assertNotFound(() -> lessonClient.getLessonBySlug(adminToken, "lesson-a"))
                .hasMessageContaining("Lesson 'lesson-a' not found.");

        lesson = lessonClient.updateLesson(adminToken, lesson.getJid(), new LessonUpdateData.Builder()
                .slug("lesson-newer")
                .build());
        assertThat(lesson.getSlug()).isEqualTo("lesson-newer");
        assertThat(lesson.getAdditionalNote()).isEqualTo("This is a new lesson");

        lesson = lessonClient.updateLesson(adminToken, lesson.getJid(), new LessonUpdateData.Builder()
                .additionalNote("")
                .build());
        assertThat(lesson.getSlug()).isEqualTo("lesson-newer");
        assertThat(lesson.getAdditionalNote()).isEmpty();
    }

    @Test
    void create_update_lesson__bad_request() {
        createLesson(ADMIN, "lesson-a");
        Lesson lesson = createLesson(ADMIN, "lesson-b");

        assertBadRequest(() -> createLesson(ADMIN, "lesson-a"))
                .hasFieldOrPropertyWithValue("type", SLUG_ALREADY_EXISTS)
                .hasMessageContaining("Lesson slug 'lesson-a' already exists.");
        assertBadRequest(() -> lessonClient.updateLesson(adminToken, lesson.getJid(), updateData("lesson-a")))
                .hasFieldOrPropertyWithValue("type", SLUG_ALREADY_EXISTS)
                .hasMessageContaining("Lesson slug 'lesson-a' already exists.");

        assertBadRequest(() -> lessonClient.createLesson(adminToken, new LessonCreateData.Builder()
                .slug("lesson-c")
                .additionalNote("")
                .initialLanguage("bogus")
                .build()))
                .hasMessageContaining("Unknown language: 'bogus'.");

        assertThat(lessonClient.getLessons(adminToken, new GetLessonsParams()).getData().getPage())
                .extracting(Lesson::getSlug)
                .containsExactly("lesson-b", "lesson-a");
    }

    @Test
    void get_lessons() {
        Lesson adminLesson = createLesson(ADMIN, "lesson-a");
        Lesson authorLesson = createLessonAsFormerAdmin(author, "lesson-b");

        var response = lessonClient.getLessons(adminToken, new GetLessonsParams());
        assertThat(response.getData().getPage())
                .extracting(Lesson::getJid)
                .containsExactly(authorLesson.getJid(), adminLesson.getJid());
        assertThat(response.getProfilesMap()).containsOnlyKeys(admin.getJid(), author.getJid());

        var params = new GetLessonsParams();
        params.term = "lesson-a";
        assertThat(lessonClient.getLessons(adminToken, params).getData().getPage())
                .extracting(Lesson::getJid)
                .containsExactly(adminLesson.getJid());

        response = lessonClient.getLessons(tokenOf(AUTHOR), new GetLessonsParams());
        assertThat(response.getData().getPage()).extracting(Lesson::getJid).containsExactly(authorLesson.getJid());
        assertThat(response.getProfilesMap()).containsOnlyKeys(author.getJid());
    }

    @Test
    void create_lesson__access() {
        assertAccess(token -> lessonClient.createLesson(token, createData(randomString())))
                .unauthorized(GUEST)
                .forbidden(USER, AUTHOR)
                .permitted(ADMIN);
    }

    @Test
    void update_get_lesson__access() {
        Lesson lesson = createLessonAsFormerAdmin(author, "lesson");

        assertAccess(
                token -> lessonClient.getLesson(token, lesson.getJid()),
                token -> lessonClient.updateLesson(token, lesson.getJid(), updateData("lesson")))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN, AUTHOR);

        assertAccess(token -> lessonClient.getLessonBySlug(token, "lesson"))
                .unauthorized(GUEST)
                .notFound(USER)
                .permitted(ADMIN, AUTHOR);
    }

    private Lesson createLessonAsFormerAdmin(User author, String slug) {
        roleClient.setRoles(adminToken, author.getJid(), Set.of(UserRole.TRAINING_ADMIN));
        Lesson lesson = createLesson(author.getUsername(), slug);
        roleClient.setRoles(adminToken, author.getJid(), Set.of());
        return lesson;
    }

    private static LessonCreateData createData(String slug) {
        return new LessonCreateData.Builder()
                .slug(slug)
                .additionalNote("")
                .initialLanguage("en-US")
                .build();
    }

    private static LessonUpdateData updateData(String slug) {
        return new LessonUpdateData.Builder().slug(slug).additionalNote("").build();
    }
}
