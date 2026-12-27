package judgels.client;

import feign.Headers;
import feign.Param;
import feign.RequestLine;
import java.util.List;
import judgels.api.training.problemset.problem.ProblemSetProblem;
import judgels.api.training.problemset.problem.ProblemSetProblemData;
import judgels.api.training.problemset.problem.ProblemSetProblemEditorialResponse;
import judgels.api.training.problemset.problem.ProblemSetProblemReportResponse;
import judgels.api.training.problemset.problem.ProblemSetProblemsResponse;
import judgels.api.training.problemset.problem.programming.ProblemSetProblemWorksheet;

public interface ProblemSetProblemClient {
    @RequestLine("GET /api/v2/problemsets/{problemSetJid}/problems")
    @Headers("Authorization: Bearer {token}")
    ProblemSetProblemsResponse getProblems(@Param("token") String token, @Param("problemSetJid") String problemSetJid);

    @RequestLine("GET /api/v2/problemsets/{problemSetJid}/problems/{problemAlias}")
    @Headers("Authorization: Bearer {token}")
    ProblemSetProblem getProblem(
            @Param("token") String token,
            @Param("problemSetJid") String problemSetJid,
            @Param("problemAlias") String problemAlias);

    @RequestLine("GET /api/v2/problemsets/{problemSetJid}/problems/{problemAlias}/worksheet")
    @Headers("Authorization: Bearer {token}")
    ProblemSetProblemWorksheet getProblemWorksheet(
            @Param("token") String token,
            @Param("problemSetJid") String problemSetJid,
            @Param("problemAlias") String problemAlias);

    @RequestLine("GET /api/v2/problemsets/{problemSetJid}/problems/{problemAlias}/report")
    @Headers("Authorization: Bearer {token}")
    ProblemSetProblemReportResponse getProblemReport(
            @Param("token") String token,
            @Param("problemSetJid") String problemSetJid,
            @Param("problemAlias") String problemAlias);

    @RequestLine("GET /api/v2/problemsets/{problemSetJid}/problems/{problemAlias}/editorial")
    @Headers("Authorization: Bearer {token}")
    ProblemSetProblemEditorialResponse getProblemEditorial(
            @Param("token") String token,
            @Param("problemSetJid") String problemSetJid,
            @Param("problemAlias") String problemAlias);

    @RequestLine("PUT /api/v2/problemsets/{problemSetJid}/problems")
    @Headers({"Authorization: Bearer {token}", "Content-Type: application/json"})
    void setProblems(
            @Param("token") String token,
            @Param("problemSetJid") String problemSetJid,
            List<ProblemSetProblemData> data);
}
