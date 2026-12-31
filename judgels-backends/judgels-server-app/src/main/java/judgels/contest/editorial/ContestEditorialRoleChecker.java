package judgels.contest.editorial;

import jakarta.inject.Inject;
import judgels.api.contest.Contest;
import judgels.contest.ContestRoleChecker;
import judgels.contest.ContestTimer;
import judgels.contest.module.ContestModuleStore;

public class ContestEditorialRoleChecker {
    private final ContestRoleChecker contestRoleChecker;
    private final ContestTimer contestTimer;
    private final ContestModuleStore moduleStore;

    @Inject
    public ContestEditorialRoleChecker(
            ContestRoleChecker contestRoleChecker,
            ContestTimer contestTimer,
            ContestModuleStore moduleStore) {

        this.contestRoleChecker = contestRoleChecker;
        this.contestTimer = contestTimer;
        this.moduleStore = moduleStore;
    }

    public boolean canView(String userJid, Contest contest) {
        return contestRoleChecker.canView(userJid, contest)
                && contestTimer.hasEnded(contest)
                && moduleStore.hasEditorialModule(contest.getJid());
    }
}
