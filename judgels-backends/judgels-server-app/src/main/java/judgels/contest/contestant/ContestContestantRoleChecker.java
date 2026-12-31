package judgels.contest.contestant;

import static judgels.api.contest.supervisor.SupervisorManagementPermission.CONTESTANT;

import jakarta.inject.Inject;
import java.util.Optional;
import judgels.api.contest.Contest;
import judgels.api.contest.contestant.ContestContestantState;
import judgels.api.contest.module.DivisionModuleConfig;
import judgels.api.user.rating.UserRating;
import judgels.contest.ContestRoleChecker;
import judgels.contest.ContestTimer;
import judgels.contest.module.ContestModuleStore;
import judgels.contest.rating.ContestRatingProvider;
import judgels.contest.supervisor.ContestSupervisorStore;
import judgels.persistence.dao.ContestRoleDao;

public class ContestContestantRoleChecker {
    private final ContestRoleChecker contestRoleChecker;
    private final ContestRoleDao contestRoleDao;
    private final ContestTimer contestTimer;
    private final ContestRatingProvider ratingProvider;
    private final ContestModuleStore moduleStore;
    private final ContestSupervisorStore supervisorStore;

    @Inject
    public ContestContestantRoleChecker(
            ContestRoleChecker contestRoleChecker,
            ContestRoleDao contestRoleDao,
            ContestTimer contestTimer,
            ContestRatingProvider ratingProvider,
            ContestModuleStore moduleStore,
            ContestSupervisorStore supervisorStore) {

        this.contestRoleChecker = contestRoleChecker;
        this.contestTimer = contestTimer;
        this.ratingProvider = ratingProvider;
        this.contestRoleDao = contestRoleDao;
        this.moduleStore = moduleStore;
        this.supervisorStore = supervisorStore;
    }

    public boolean canViewApproved(String userJid, Contest contest) {
        return contestRoleChecker.canView(userJid, contest);
    }

    public boolean canRegister(String userJid, Optional<UserRating> rating, Contest contest) {
        return canRegisterIgnoringDivision(userJid, contest) && canRegisterInDivision(rating, contest);
    }

    public boolean canUnregister(String userJid, Contest contest) {
        return contestRoleDao.isContestant(userJid, contest.getJid())
                && moduleStore.hasRegistrationModule(contest.getJid())
                && !contestTimer.hasBegun(contest);
    }

    public ContestContestantState getContestantState(String userJid, Optional<UserRating> rating, Contest contest) {
        if (canRegisterIgnoringDivision(userJid, contest)) {
            if (canRegisterInDivision(rating, contest)) {
                return ContestContestantState.REGISTRABLE;
            }
            return ContestContestantState.REGISTRABLE_WRONG_DIVISION;
        } else if (canUnregister(userJid, contest)) {
            return ContestContestantState.REGISTRANT;
        } else if (contestRoleDao.isContestant(userJid, contest.getJid())) {
            return ContestContestantState.CONTESTANT;
        }
        return ContestContestantState.NONE;
    }

    public boolean canSupervise(String userJid, Contest contest) {
        return contestRoleChecker.canSupervise(userJid, contest);
    }

    public boolean canManage(String userJid, Contest contest) {
        return contestRoleChecker.canManage(userJid, contest)
                || supervisorStore.isSupervisorWithManagementPermission(contest.getJid(), userJid, CONTESTANT);
    }

    private boolean canRegisterIgnoringDivision(String userJid, Contest contest) {
        return contestRoleChecker.canView(userJid, contest)
                && !contestRoleDao.isContestant(userJid, contest.getJid())
                && !canSupervise(userJid, contest)
                && moduleStore.hasRegistrationModule(contest.getJid())
                && !contestTimer.hasEnded(contest);
    }

    private boolean canRegisterInDivision(Optional<UserRating> rating, Contest contest) {
        Optional<DivisionModuleConfig> maybeConfig = moduleStore.getDivisionModuleConfig(contest.getJid());
        if (!maybeConfig.isPresent()) {
            return true;
        }
        DivisionModuleConfig config = maybeConfig.get();
        if (ratingProvider.isRatingInDivision(rating, config.getDivision())) {
            return true;
        }
        if (!config.getAllowHigherDivisionsUnofficially()) {
            return false;
        }
        for (int division = 1; division < config.getDivision(); division++) {
            if (ratingProvider.isRatingInDivision(rating, division)) {
                return true;
            }
        }
        return false;
    }
}
