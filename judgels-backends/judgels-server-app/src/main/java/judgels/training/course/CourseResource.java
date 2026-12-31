package judgels.training.course;

import static jakarta.ws.rs.core.HttpHeaders.AUTHORIZATION;
import static jakarta.ws.rs.core.MediaType.APPLICATION_JSON;
import static judgels.core.JudgelsRequestChecks.checkAllowed;
import static judgels.core.JudgelsRequestChecks.checkFound;
import static judgels.core.JudgelsRequestChecks.checkNameValid;
import static judgels.core.JudgelsRequestChecks.checkSlugValid;

import com.google.common.collect.Lists;
import io.dropwizard.hibernate.UnitOfWork;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import judgels.api.training.course.Course;
import judgels.api.training.course.CourseCreateData;
import judgels.api.training.course.CourseProgress;
import judgels.api.training.course.CourseUpdateData;
import judgels.api.training.course.CoursesResponse;
import judgels.api.training.curriculum.Curriculum;
import judgels.core.JudgelsRequestChecks;
import judgels.core.api.AuthHeader;
import judgels.session.ActorChecker;
import judgels.training.curriculum.CurriculumStore;
import judgels.training.stats.StatsStore;
import judgels.user.role.TrainingAdminRoleChecker;

@Path("/api/v2/courses")
public class CourseResource {
    @Inject protected ActorChecker actorChecker;
    @Inject protected TrainingAdminRoleChecker roleChecker;
    @Inject protected CourseStore courseStore;
    @Inject protected CurriculumStore curriculumStore;
    @Inject protected StatsStore statsStore;

    @Inject public CourseResource() {}

    @GET
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public CoursesResponse getCourses(@HeaderParam(AUTHORIZATION) Optional<AuthHeader> authHeader) {
        String actorJid = actorChecker.check(authHeader);

        List<Course> courses = courseStore.getCourses();
        Optional<Curriculum> curriculum = curriculumStore.getCurriculum();

        var courseJids = Lists.transform(courses, Course::getJid);
        Map<String, CourseProgress> courseProgressMap = statsStore.getCourseProgressesMap(actorJid, courseJids);
        return new CoursesResponse.Builder()
                .data(courses)
                .curriculum(curriculum)
                .courseProgressesMap(courseProgressMap)
                .build();
    }

    @GET
    @Path("/slug/{courseSlug}")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public Course getCourseBySlug(
            @HeaderParam(AUTHORIZATION) Optional<AuthHeader> authHeader,
            @PathParam("courseSlug") String courseSlug) {

        actorChecker.check(authHeader);

        return checkFound("Course", courseSlug, courseStore.getCourseBySlug(courseSlug));
    }

    @POST
    @Consumes(APPLICATION_JSON)
    @Produces(APPLICATION_JSON)
    @UnitOfWork
    public Course createCourse(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            CourseCreateData data) {

        String actorJid = actorChecker.check(authHeader);
        checkAllowed(roleChecker.isAdmin(actorJid));
        checkSlugValid(data.getSlug());
        checkNameValid(data.getName());

        return courseStore.createCourse(data);
    }

    @POST
    @Path("/{courseJid}")
    @Consumes(APPLICATION_JSON)
    @Produces(APPLICATION_JSON)
    @UnitOfWork
    public Course updateCourse(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("courseJid") String courseJid,
            CourseUpdateData data) {

        String actorJid = actorChecker.check(authHeader);
        Course course = checkFound("Course", courseJid, courseStore.getCourseByJid(courseJid));
        checkAllowed(roleChecker.isAdmin(actorJid));
        checkSlugValid(data.getSlug(), course.getSlug());
        data.getName().ifPresent(JudgelsRequestChecks::checkNameValid);

        return courseStore.updateCourse(courseJid, data);
    }
}
