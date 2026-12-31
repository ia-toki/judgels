package judgels.client;

import feign.Headers;
import feign.Param;
import feign.QueryMap;
import feign.RequestLine;
import feign.Response;
import feign.form.FormData;
import judgels.api.contest.submission.programming.ContestSubmissionsResponse;
import judgels.api.contest.submission.programming.ContestUserProblemSubmissionsResponse;
import judgels.api.submission.programming.Submission;
import judgels.api.submission.programming.SubmissionWithSourceResponse;

public interface ContestSubmissionClient {
    class GetSubmissionsParams {
        public String username;
        public String problemAlias;
    }

    @RequestLine("GET /api/v2/contests/submissions/programming?contestJid={contestJid}")
    @Headers("Authorization: Bearer {token}")
    ContestSubmissionsResponse getSubmissions(
            @Param("token") String token,
            @Param("contestJid") String contestJid,
            @QueryMap GetSubmissionsParams params);

    @RequestLine("GET /api/v2/contests/submissions/programming/user-problem?contestJid={contestJid}&username={username}&problemAlias={problemAlias}")
    @Headers("Authorization: Bearer {token}")
    ContestUserProblemSubmissionsResponse getUserProblemSubmissions(
            @Param("token") String token,
            @Param("contestJid") String contestJid,
            @Param("username") String username,
            @Param("problemAlias") String problemAlias);

    @RequestLine("GET /api/v2/contests/submissions/programming/id/{submissionId}")
    @Headers("Authorization: Bearer {token}")
    SubmissionWithSourceResponse getSubmissionWithSourceById(
            @Param("token") String token,
            @Param("submissionId") long submissionId);

    @RequestLine("POST /api/v2/contests/submissions/programming")
    @Headers({"Authorization: Bearer {token}", "Content-Type: multipart/form-data"})
    Submission createSubmission(
            @Param("token") String token,
            @Param("contestJid") String contestJid,
            @Param("problemAlias") String problemAlias,
            @Param("gradingLanguage") String gradingLanguage,
            @Param("sourceFiles.source") FormData file);

    @RequestLine("POST /api/v2/contests/submissions/programming/{submissionJid}/regrade")
    @Headers("Authorization: Bearer {token}")
    void regradeSubmission(@Param("token") String token, @Param("submissionJid") String submissionJid);

    @RequestLine("POST /api/v2/contests/submissions/programming/regrade?contestJid={contestJid}")
    @Headers("Authorization: Bearer {token}")
    void regradeSubmissions(
            @Param("token") String token,
            @Param("contestJid") String contestJid,
            @QueryMap GetSubmissionsParams params);

    @RequestLine("GET /api/v2/contests/submissions/programming/{submissionJid}/download")
    @Headers("Authorization: Bearer {token}")
    Response downloadSubmission(
            @Param("token") String token,
            @Param("submissionJid") String submissionJid);

    class DownloadSubmissionsParams {
        public String contestJid;
        public String username;
        public String problemAlias;
        public Long lastSubmissionId;
        public Integer limit;
    }

    @RequestLine("GET /api/v2/contests/submissions/programming/download")
    @Headers("Authorization: Bearer {token}")
    Response downloadSubmissions(
            @Param("token") String token,
            @QueryMap DownloadSubmissionsParams params);
}
