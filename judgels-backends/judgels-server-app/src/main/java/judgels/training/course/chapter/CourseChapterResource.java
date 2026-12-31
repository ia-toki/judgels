package judgels.training.course.chapter;

import static com.google.common.base.Preconditions.checkArgument;
import static jakarta.ws.rs.core.HttpHeaders.AUTHORIZATION;
import static jakarta.ws.rs.core.MediaType.APPLICATION_JSON;
import static java.util.stream.Collectors.toList;
import static java.util.stream.Collectors.toSet;
import static judgels.core.JudgelsRequestChecks.checkAliasesValid;
import static judgels.core.JudgelsRequestChecks.checkAllowed;
import static judgels.core.JudgelsRequestChecks.checkFound;

import com.google.common.collect.Lists;
import com.google.common.collect.Sets;
import io.dropwizard.hibernate.UnitOfWork;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import judgels.api.training.chapter.Chapter;
import judgels.api.training.chapter.ChapterInfo;
import judgels.api.training.chapter.ChapterProgress;
import judgels.api.training.chapter.lesson.ChapterLesson;
import judgels.api.training.course.CourseErrors;
import judgels.api.training.course.chapter.CourseChapter;
import judgels.api.training.course.chapter.CourseChapterData;
import judgels.api.training.course.chapter.CourseChapterResponse;
import judgels.api.training.course.chapter.CourseChapterUserProgressesData;
import judgels.api.training.course.chapter.CourseChapterUserProgressesResponse;
import judgels.api.training.course.chapter.CourseChaptersResponse;
import judgels.core.api.AuthHeader;
import judgels.session.ActorChecker;
import judgels.training.chapter.ChapterStore;
import judgels.training.chapter.lesson.ChapterLessonStore;
import judgels.training.course.CourseStore;
import judgels.training.stats.StatsStore;
import judgels.user.UserStore;
import judgels.user.role.TrainingAdminRoleChecker;

@Path("/api/v2/courses/{courseJid}/chapters")
public class CourseChapterResource {
    @Inject protected ActorChecker actorChecker;
    @Inject protected TrainingAdminRoleChecker roleChecker;
    @Inject protected CourseStore courseStore;
    @Inject protected CourseChapterStore courseChapterStore;
    @Inject protected ChapterStore chapterStore;
    @Inject protected ChapterLessonStore chapterLessonStore;
    @Inject protected StatsStore statsStore;
    @Inject protected UserStore userStore;

    @Inject public CourseChapterResource() {}

    @GET
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public CourseChaptersResponse getChapters(
            @HeaderParam(AUTHORIZATION) Optional<AuthHeader> authHeader,
            @PathParam("courseJid") String courseJid) {

        String actorJid = actorChecker.check(authHeader);
        checkFound("Course", courseJid, courseStore.getCourseByJid(courseJid));

        List<CourseChapter> chapters = courseChapterStore.getChapters(courseJid);

        var chapterJids = Lists.transform(chapters, CourseChapter::getChapterJid);
        Map<String, ChapterInfo> chaptersMap = chapterStore.getChapterInfosByJids(chapterJids);
        Map<String, ChapterProgress> chapterProgressesMap = statsStore.getChapterProgressesMap(actorJid, chapterJids);

        return new CourseChaptersResponse.Builder()
                .data(chapters)
                .chaptersMap(chaptersMap)
                .chapterProgressesMap(chapterProgressesMap)
                .build();
    }

    @GET
    @Path("/{chapterAlias}")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public CourseChapterResponse getChapter(
            @HeaderParam(AUTHORIZATION) Optional<AuthHeader> authHeader,
            @PathParam("courseJid") String courseJid,
            @PathParam("chapterAlias") String chapterAlias) {

        actorChecker.check(authHeader);

        checkFound("Course", courseJid, courseStore.getCourseByJid(courseJid));

        CourseChapter courseChapter = checkFound(
                "Chapter", chapterAlias, courseChapterStore.getChapterByAlias(courseJid, chapterAlias));
        Chapter chapter = checkFound(
                "Chapter", courseChapter.getChapterJid(), chapterStore.getChapterByJid(courseChapter.getChapterJid()));
        List<String> lessonAliases = Lists.transform(
                chapterLessonStore.getLessons(chapter.getJid()),
                ChapterLesson::getAlias);
        return new CourseChapterResponse.Builder()
                .jid(chapter.getJid())
                .name(chapter.getName())
                .lessonAliases(lessonAliases)
                .build();
    }

    @POST
    @Path("/user-progresses")
    @Consumes(APPLICATION_JSON)
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public CourseChapterUserProgressesResponse getChapterUserProgresses(
            @HeaderParam(AUTHORIZATION) Optional<AuthHeader> authHeader,
            @PathParam("courseJid") String courseJid,
            CourseChapterUserProgressesData data) {

        actorChecker.check(authHeader);

        checkFound("Course", courseJid, courseStore.getCourseByJid(courseJid));

        checkArgument(data.getUsernames().size() <= 100, "Cannot get more than 100 users.");

        List<CourseChapter> chapters = courseChapterStore.getChapters(courseJid);

        var chapterJids = Lists.transform(chapters, CourseChapter::getChapterJid);
        Map<String, Integer> totalProblemsMap = statsStore.getChapterTotalProblemsMap(chapterJids);
        List<Integer> totalProblemsList = chapters.stream()
                .map(CourseChapter::getChapterJid)
                .map(totalProblemsMap::get)
                .collect(toList());

        Map<String, String> usernameToJidsMap = userStore.translateUsernamesToJids(data.getUsernames());
        Map<String, Map<String, Integer>> userSolvedProblemsMap = statsStore.getUserChapterSolvedProblemsMap(
                    usernameToJidsMap.values(),
                    chapterJids);

        Map<String, List<Integer>> userProgressesMap = new LinkedHashMap<>();
        for (String username : data.getUsernames()) {
            String userJid = checkFound("User", username, Optional.ofNullable(usernameToJidsMap.get(username)));
            userProgressesMap.put(username, chapters.stream()
                    .map(CourseChapter::getChapterJid)
                    .map(chapterJid -> userSolvedProblemsMap.get(userJid).get(chapterJid))
                    .collect(toList()));
        }

        return new CourseChapterUserProgressesResponse.Builder()
                .totalProblemsList(totalProblemsList)
                .userProgressesMap(userProgressesMap)
                .build();
    }

    @PUT
    @Consumes(APPLICATION_JSON)
    @UnitOfWork
    public void setChapters(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("courseJid") String courseJid,
            List<CourseChapterData> data) {

        String actorJid = actorChecker.check(authHeader);
        checkFound("Course", courseJid, courseStore.getCourseByJid(courseJid));
        checkAllowed(roleChecker.isAdmin(actorJid));

        Set<String> aliases = data.stream().map(CourseChapterData::getAlias).collect(toSet());
        Set<String> slugs = data.stream().map(CourseChapterData::getSlug).collect(toSet());

        checkAliasesValid(aliases);
        checkArgument(aliases.size() == data.size(), "Chapter aliases must be unique");
        checkArgument(slugs.size() == data.size(), "Chapter slugs must be unique");

        Map<String, String> slugToJidMap = chapterStore.translateSlugsToJids(slugs);

        Set<String> notFoundSlugs = Sets.difference(slugs, slugToJidMap.keySet());
        if (!notFoundSlugs.isEmpty()) {
            throw CourseErrors.chapterSlugsNotFound(new TreeSet<>(notFoundSlugs));
        }

        List<CourseChapter> setData = data.stream().map(chapter ->
                new CourseChapter.Builder()
                        .alias(chapter.getAlias())
                        .chapterJid(slugToJidMap.get(chapter.getSlug()))
                        .build())
                .collect(toList());

        courseChapterStore.setChapters(courseJid, setData);
    }
}
