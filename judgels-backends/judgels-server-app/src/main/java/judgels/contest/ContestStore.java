package judgels.contest;

import static java.time.temporal.ChronoUnit.MILLIS;
import static java.util.stream.Collectors.toMap;

import com.google.common.collect.Lists;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import judgels.api.contest.Contest;
import judgels.api.contest.ContestCreateData;
import judgels.api.contest.ContestDescription;
import judgels.api.contest.ContestErrors;
import judgels.api.contest.ContestInfo;
import judgels.api.contest.ContestStyle;
import judgels.api.contest.ContestUpdateData;
import judgels.persistence.api.OrderDir;
import judgels.persistence.api.Page;
import judgels.persistence.dao.ContestDao;
import judgels.persistence.dao.ContestDao.ContestQueryBuilder;
import judgels.persistence.model.ContestModel;
import judgels.persistence.model.ContestModel_;

@Singleton
public class ContestStore {
    // 1 January 2100, far enough that an unfinished contest doesn't start by accident.
    private static final Instant DEFAULT_BEGIN_TIME = Instant.ofEpochSecond(4102444800L);
    private static final Duration DEFAULT_DURATION = Duration.ofHours(5);

    private final ContestDao contestDao;

    @Inject
    public ContestStore(ContestDao contestDao) {
        this.contestDao = contestDao;
    }

    public Optional<Contest> getContestByJid(String contestJid) {
        return contestDao.selectByJid(contestJid).map(ContestStore::fromModel);
    }

    public Map<String, ContestInfo> getContestInfosByJids(Collection<String> contestJids) {
        return contestDao.selectByJids(contestJids)
                .values()
                .stream()
                .collect(toMap(
                        c -> c.jid,
                        c -> new ContestInfo.Builder()
                                .slug(c.slug)
                                .name(c.name)
                                .beginTime(c.beginTime)
                                .build()));
    }

    public Optional<Contest> getContestBySlug(String contestSlug) {
        return contestDao.selectBySlug(contestSlug).map(ContestStore::fromModel);
    }

    public Map<String, String> translateSlugsToJids(Collection<String> slugs) {
        return contestDao.selectAllBySlugs(slugs).stream()
                .collect(toMap(m -> m.slug, m -> m.jid));
    }

    public Page<Contest> getContests(Optional<String> userJid, Optional<String> termFilter, int pageNumber, int pageSize) {
        ContestQueryBuilder query = contestDao.select();

        if (userJid.isPresent()) {
            query.whereUserCanView(userJid.get());
        }
        if (termFilter.isPresent()) {
            query.whereTermsMatch(termFilter.get());
        }

        return query
                .orderBy(ContestModel_.BEGIN_TIME, OrderDir.DESC)
                .paged(pageNumber, pageSize)
                .mapPage(p -> Lists.transform(p, ContestStore::fromModel));
    }

    public List<Contest> getActiveContests(Optional<String> userJid) {
        ContestQueryBuilder query = contestDao
                .select()
                .whereActive();

        if (userJid.isPresent()) {
            query.whereUserCanView(userJid.get());
        }

        return Lists.transform(query
                .orderBy(ContestModel_.BEGIN_TIME, OrderDir.ASC)
                .all(), ContestStore::fromModel);
    }

    public List<Contest> getRunningContests() {
        return Lists.transform(contestDao
                .select()
                .whereRunning()
                .orderBy(ContestModel_.BEGIN_TIME, OrderDir.ASC)
                .all(), ContestStore::fromModel);
    }

    public List<Contest> getPubliclyParticipatedContests(String userJid) {
        return Lists.transform(contestDao
                .select()
                .wherePublic()
                .whereEnded()
                .whereUserParticipated(userJid)
                .orderBy(ContestModel_.BEGIN_TIME, OrderDir.ASC)
                .all(), ContestStore::fromModel);
    }

    public List<Contest> getPublicContestsAfter(Instant time) {
        return Lists.transform(contestDao
                .select()
                .wherePublic()
                .whereEnded()
                .whereBeginsAfter(time)
                .orderBy(ContestModel_.BEGIN_TIME, OrderDir.ASC)
                .all(), ContestStore::fromModel);
    }

    public Contest createContest(ContestCreateData data) {
        if (contestDao.selectBySlug(data.getSlug()).isPresent()) {
            throw ContestErrors.slugAlreadyExists(data.getSlug());
        }

        ContestModel model = new ContestModel();
        model.slug = data.getSlug();
        model.name = data.getName().orElse(data.getSlug());
        model.description = "";
        model.style = data.getStyle().orElse(ContestStyle.ICPC).name();
        model.beginTime = data.getBeginTime().orElse(DEFAULT_BEGIN_TIME);
        model.duration = data.getDuration().orElse(DEFAULT_DURATION).toMillis();

        return fromModel(contestDao.insert(model));
    }

    public Contest updateContest(String contestJid, ContestUpdateData data) {
        ContestModel model = contestDao.findByJid(contestJid);
        if (data.getSlug().isPresent()) {
            String newSlug = data.getSlug().get();
            if (model.slug == null || !model.slug.equals(newSlug)) {
                if (contestDao.selectBySlug(newSlug).isPresent()) {
                    throw ContestErrors.slugAlreadyExists(newSlug);
                }
            }
        }

        data.getSlug().ifPresent(slug -> model.slug = slug);
        data.getName().ifPresent(name -> model.name = name);
        data.getStyle().ifPresent(style -> model.style = style.name());
        data.getBeginTime().ifPresent(time -> model.beginTime = time);
        data.getDuration().ifPresent(duration -> model.duration = duration.toMillis());
        return fromModel(contestDao.update(model));
    }

    public String getContestDescription(String contestJid) {
        return contestDao.findByJid(contestJid).description;
    }

    public ContestDescription updateContestDescription(String contestJid, ContestDescription description) {
        ContestModel model = contestDao.findByJid(contestJid);
        model.description = description.getDescription();
        contestDao.update(model);
        return description;
    }

    private static Contest fromModel(ContestModel model) {
        return new Contest.Builder()
                .id(model.id)
                .jid(model.jid)
                .slug(Optional.ofNullable(model.slug).orElse("" + model.id))
                .name(model.name)
                .style(ContestStyle.valueOf(model.style))
                .beginTime(model.beginTime)
                .duration(Duration.of(model.duration, MILLIS))
                .build();
    }
}
