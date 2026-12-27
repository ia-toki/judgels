package judgels.api;

import java.util.List;
import judgels.BaseJudgelsApiIntegrationTests;
import org.junit.jupiter.api.AfterEach;

public abstract class BaseCatalogApiIntegrationTests extends BaseJudgelsApiIntegrationTests {
    @AfterEach
    void deleteCatalog() {
        for (String table : List.of(
                "sandalphon_lesson",
                "sandalphon_problem",
                "sandalphon_problem_partner",
                "sandalphon_problem_setter",
                "sandalphon_problem_tag")) {
            executeSql("DELETE FROM " + table);
        }
    }
}
