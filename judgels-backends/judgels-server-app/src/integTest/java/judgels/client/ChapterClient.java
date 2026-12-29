package judgels.client;

import feign.Headers;
import feign.Param;
import feign.RequestLine;
import judgels.api.training.chapter.Chapter;
import judgels.api.training.chapter.ChapterCreateData;
import judgels.api.training.chapter.ChapterUpdateData;
import judgels.api.training.chapter.ChaptersResponse;

public interface ChapterClient {
    @RequestLine("GET /api/v2/chapters")
    @Headers("Authorization: Bearer {token}")
    ChaptersResponse getChapters(@Param("token") String token);

    @RequestLine("GET /api/v2/chapters/slug/{chapterSlug}")
    @Headers("Authorization: Bearer {token}")
    Chapter getChapterBySlug(@Param("token") String token, @Param("chapterSlug") String chapterSlug);

    @RequestLine("POST /api/v2/chapters")
    @Headers({"Authorization: Bearer {token}", "Content-Type: application/json"})
    Chapter createChapter(@Param("token") String token, ChapterCreateData data);

    @RequestLine("POST /api/v2/chapters/{chapterJid}")
    @Headers({"Authorization: Bearer {token}", "Content-Type: application/json"})
    Chapter updateChapter(
            @Param("token") String token,
            @Param("chapterJid") String chapterJid,
            ChapterUpdateData data);
}
