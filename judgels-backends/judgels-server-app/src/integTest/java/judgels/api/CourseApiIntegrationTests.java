package judgels.api;

import static judgels.api.training.course.CourseErrors.SLUG_ALREADY_EXISTS;
import static org.assertj.core.api.Assertions.assertThat;

import judgels.api.training.course.Course;
import judgels.api.training.course.CourseCreateData;
import judgels.api.training.course.CourseUpdateData;
import org.junit.jupiter.api.Test;

class CourseApiIntegrationTests extends BaseTrainingApiIntegrationTests {
    @Test
    void create_update_get_course() {
        Course course = courseClient.createCourse(adminToken, new CourseCreateData.Builder()
                .slug("course-a")
                .name("Course A")
                .description("This is course A")
                .build());
        assertThat(course.getSlug()).isEqualTo("course-a");
        assertThat(course.getName()).isEqualTo("Course A");
        assertThat(course.getDescription()).isEqualTo("This is course A");

        Course courseB = createCourse("course-b");
        assertThat(courseClient.getCourses(tokenOf(GUEST)).getData()).containsExactly(course, courseB);

        course = courseClient.updateCourse(adminToken, course.getJid(), new CourseUpdateData.Builder()
                .slug("course-new")
                .name("New Course")
                .description("This is a new course")
                .build());
        assertThat(course.getSlug()).isEqualTo("course-new");
        assertThat(course.getName()).isEqualTo("New Course");
        assertThat(course.getDescription()).isEqualTo("This is a new course");

        assertThat(courseClient.getCourses(tokenOf(GUEST)).getData()).containsExactly(courseB, course);
        assertThat(courseClient.getCourseBySlug(tokenOf(GUEST), "course-new")).isEqualTo(course);
        assertNotFound(() -> courseClient.getCourseBySlug(tokenOf(GUEST), "course-a"))
                .hasMessageContaining("Course 'course-a' not found.");
    }

    @Test
    void create_update_course__bad_request() {
        Course courseA = createCourse("course-a");
        Course courseB = createCourse("course-b");

        assertBadRequest(() -> createCourse("course-a"))
                .hasFieldOrPropertyWithValue("type", SLUG_ALREADY_EXISTS)
                .hasMessageContaining("Course slug 'course-a' already exists.");
        assertBadRequest(() -> courseClient.updateCourse(
                adminToken,
                courseB.getJid(),
                new CourseUpdateData.Builder().slug("course-a").build()))
                .hasFieldOrPropertyWithValue("type", SLUG_ALREADY_EXISTS)
                .hasMessageContaining("Course slug 'course-a' already exists.");

        assertThat(courseClient.getCourses(userToken).getData()).containsExactlyInAnyOrder(courseA, courseB);
    }

    @Test
    void create_update_course__access() {
        Course course = createCourse("course");

        assertAccess(
                token -> courseClient.createCourse(token, new CourseCreateData.Builder()
                        .slug(randomString())
                        .name("Course")
                        .build()),
                token -> courseClient.updateCourse(token, course.getJid(), new CourseUpdateData.Builder().build()))
                .unauthorized(GUEST)
                .forbidden(USER)
                .permitted(ADMIN);
    }
}
