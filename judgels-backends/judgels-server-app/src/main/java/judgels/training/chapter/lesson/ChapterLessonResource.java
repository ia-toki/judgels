package judgels.training.chapter.lesson;

import static com.google.common.base.Preconditions.checkArgument;
import static jakarta.ws.rs.core.HttpHeaders.AUTHORIZATION;
import static jakarta.ws.rs.core.MediaType.APPLICATION_JSON;
import static judgels.core.JudgelsRequestChecks.checkAliasesValid;
import static judgels.core.JudgelsRequestChecks.checkAllowed;
import static judgels.core.JudgelsRequestChecks.checkFound;

import com.google.common.collect.Lists;
import com.google.common.collect.Sets;
import io.dropwizard.hibernate.UnitOfWork;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.UriInfo;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import judgels.api.catalog.lesson.LessonInfo;
import judgels.api.catalog.lesson.LessonStatement;
import judgels.api.training.chapter.lesson.ChapterLesson;
import judgels.api.training.chapter.lesson.ChapterLessonData;
import judgels.api.training.chapter.lesson.ChapterLessonStatement;
import judgels.api.training.chapter.lesson.ChapterLessonsResponse;
import judgels.catalog.lesson.LessonService;
import judgels.core.api.AuthHeader;
import judgels.session.ActorChecker;
import judgels.training.chapter.ChapterErrors;
import judgels.training.chapter.ChapterNavigationStore;
import judgels.training.chapter.ChapterStore;
import judgels.user.role.TrainingAdminRoleChecker;

@Path("/api/v2/chapters/{chapterJid}/lessons")
public class ChapterLessonResource {
    @Inject protected ActorChecker actorChecker;
    @Inject protected TrainingAdminRoleChecker roleChecker;
    @Inject protected ChapterStore chapterStore;
    @Inject protected ChapterNavigationStore navigationStore;
    @Inject protected ChapterLessonStore lessonStore;
    @Inject protected LessonService lessonService;

    @Inject public ChapterLessonResource() {}

    @GET
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ChapterLessonsResponse getLessons(
            @HeaderParam(AUTHORIZATION) Optional<AuthHeader> authHeader,
            @PathParam("chapterJid") String chapterJid) {

        actorChecker.check(authHeader);
        checkFound("Chapter", chapterJid, chapterStore.getChapterByJid(chapterJid));

        List<ChapterLesson> lessons = lessonStore.getLessons(chapterJid);

        var lessonJids = Lists.transform(lessons, ChapterLesson::getLessonJid);
        Map<String, LessonInfo> lessonsMap = lessonService.getLessons(lessonJids);

        return new ChapterLessonsResponse.Builder()
                .data(lessons)
                .lessonsMap(lessonsMap)
                .build();
    }

    @PUT
    @Consumes(APPLICATION_JSON)
    @UnitOfWork
    public void setLessons(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("chapterJid") String chapterJid,
            List<ChapterLessonData> data) {

        String actorJid = actorChecker.check(authHeader);
        checkFound("Chapter", chapterJid, chapterStore.getChapterByJid(chapterJid));
        checkAllowed(roleChecker.isAdmin(actorJid));

        Set<String> aliases = data.stream().map(ChapterLessonData::getAlias).collect(Collectors.toSet());
        Set<String> slugs = data.stream().map(ChapterLessonData::getSlug).collect(Collectors.toSet());

        checkArgument(data.size() <= 100, "Cannot set more than 100 lessons.");
        checkAliasesValid(aliases);
        checkArgument(aliases.size() == data.size(), "Lesson aliases must be unique");
        checkArgument(slugs.size() == data.size(), "Lesson slugs must be unique");

        Map<String, String> slugToJidMap = lessonService.translateAllowedLessonSlugsToJids(actorJid, slugs);

        Set<String> notAllowedSlugs = Sets.difference(slugs, slugToJidMap.keySet());
        if (!notAllowedSlugs.isEmpty()) {
            throw ChapterErrors.lessonSlugsNotAllowed(new TreeSet<>(notAllowedSlugs));
        }

        List<ChapterLesson> setData = data.stream().map(lesson ->
                new ChapterLesson.Builder()
                        .alias(lesson.getAlias())
                        .lessonJid(slugToJidMap.get(lesson.getSlug()))
                        .build())
                .collect(Collectors.toList());

        lessonStore.setLessons(chapterJid, setData);
    }

    @GET
    @Path("/{lessonAlias}/statement")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ChapterLessonStatement getLessonStatement(
            @Context HttpServletRequest req,
            @Context UriInfo uriInfo,
            @HeaderParam(AUTHORIZATION) Optional<AuthHeader> authHeader,
            @PathParam("chapterJid") String chapterJid,
            @PathParam("lessonAlias") String lessonAlias,
            @QueryParam("language") Optional<String> language) {

        actorChecker.check(authHeader);
        checkFound("Chapter", chapterJid, chapterStore.getChapterByJid(chapterJid));

        ChapterLesson lesson = checkFound("Lesson", lessonAlias, lessonStore.getLessonByAlias(chapterJid, lessonAlias));
        String lessonJid = lesson.getLessonJid();
        LessonInfo lessonInfo = lessonService.getLesson(lessonJid);
        LessonStatement statement = lessonService.getLessonStatement(req, uriInfo, lesson.getLessonJid(), language);

        List<Optional<String>> previousAndNextPaths =
                navigationStore.getPreviousAndNextPathsForLesson(chapterJid, lessonAlias);

        return new ChapterLessonStatement.Builder()
                .defaultLanguage(lessonInfo.getDefaultLanguage())
                .languages(lessonInfo.getTitlesByLanguage().keySet())
                .lesson(lesson)
                .statement(statement)
                .previousResourcePath(previousAndNextPaths.get(0))
                .nextResourcePath(previousAndNextPaths.get(1))
                .build();
    }
}
