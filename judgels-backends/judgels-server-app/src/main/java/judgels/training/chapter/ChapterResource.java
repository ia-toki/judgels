package judgels.training.chapter;

import static jakarta.ws.rs.core.HttpHeaders.AUTHORIZATION;
import static jakarta.ws.rs.core.MediaType.APPLICATION_JSON;
import static judgels.core.JudgelsRequestChecks.checkAllowed;
import static judgels.core.JudgelsRequestChecks.checkFound;
import static judgels.core.JudgelsRequestChecks.checkNameValid;
import static judgels.core.JudgelsRequestChecks.checkSlugValid;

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
import judgels.api.training.chapter.Chapter;
import judgels.api.training.chapter.ChapterCreateData;
import judgels.api.training.chapter.ChapterUpdateData;
import judgels.api.training.chapter.ChaptersResponse;
import judgels.core.JudgelsRequestChecks;
import judgels.core.api.AuthHeader;
import judgels.session.ActorChecker;
import judgels.user.role.TrainingAdminRoleChecker;

@Path("/api/v2/chapters")
public class ChapterResource {
    @Inject protected ActorChecker actorChecker;
    @Inject protected TrainingAdminRoleChecker roleChecker;
    @Inject protected ChapterStore chapterStore;

    @Inject public ChapterResource() {}

    @GET
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public ChaptersResponse getChapters(@HeaderParam(AUTHORIZATION) AuthHeader authHeader) {
        String actorJid = actorChecker.check(authHeader);
        checkAllowed(roleChecker.isAdmin(actorJid));

        List<Chapter> chapters = chapterStore.getChapters();
        return new ChaptersResponse.Builder()
                .data(chapters)
                .build();
    }

    @GET
    @Path("/slug/{chapterSlug}")
    @Produces(APPLICATION_JSON)
    @UnitOfWork(readOnly = true)
    public Chapter getChapterBySlug(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("chapterSlug") String chapterSlug) {

        String actorJid = actorChecker.check(authHeader);
        checkAllowed(roleChecker.isAdmin(actorJid));

        return checkFound("Chapter", chapterSlug, chapterStore.getChapterBySlug(chapterSlug));
    }

    @POST
    @Consumes(APPLICATION_JSON)
    @Produces(APPLICATION_JSON)
    @UnitOfWork
    public Chapter createChapter(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            ChapterCreateData data) {

        String actorJid = actorChecker.check(authHeader);
        checkAllowed(roleChecker.isAdmin(actorJid));
        checkSlugValid(data.getSlug());
        checkNameValid(data.getName());

        return chapterStore.createChapter(data);
    }

    @POST
    @Path("/{chapterJid}")
    @Consumes(APPLICATION_JSON)
    @Produces(APPLICATION_JSON)
    @UnitOfWork
    public Chapter updateChapter(
            @HeaderParam(AUTHORIZATION) AuthHeader authHeader,
            @PathParam("chapterJid") String chapterJid,
            ChapterUpdateData data) {

        String actorJid = actorChecker.check(authHeader);
        Chapter chapter = checkFound("Chapter", chapterJid, chapterStore.getChapterByJid(chapterJid));
        checkAllowed(roleChecker.isAdmin(actorJid));
        checkSlugValid(data.getSlug(), chapter.getSlug());
        data.getName().ifPresent(JudgelsRequestChecks::checkNameValid);

        return chapterStore.updateChapter(chapterJid, data);
    }
}
