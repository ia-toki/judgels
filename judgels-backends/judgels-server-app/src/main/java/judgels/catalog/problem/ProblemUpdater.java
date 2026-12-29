package judgels.catalog.problem;

import jakarta.inject.Inject;
import java.util.List;
import java.util.Map;
import judgels.api.catalog.problem.setter.ProblemSetterRole;

public class ProblemUpdater {
    private final ProblemStore problemStore;

    @Inject
    public ProblemUpdater(ProblemStore problemStore) {
        this.problemStore = problemStore;
    }

    public void updateSetters(String problemJid, Map<ProblemSetterRole, List<String>> setterJidsMap) {
        Map<ProblemSetterRole, List<String>> curSetterJidsMap = problemStore.getProblemSetters(problemJid);
        for (ProblemSetterRole role : ProblemSetterRole.values()) {
            List<String> setterJids = setterJidsMap.getOrDefault(role, List.of());
            if (!setterJids.equals(curSetterJidsMap.getOrDefault(role, List.of()))) {
                problemStore.updateProblemSetters(problemJid, role, setterJids);
            }
        }
    }
}
