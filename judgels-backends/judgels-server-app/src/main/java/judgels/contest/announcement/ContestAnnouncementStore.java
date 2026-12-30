package judgels.contest.announcement;

import com.google.common.collect.Lists;
import jakarta.inject.Inject;
import java.util.Optional;
import judgels.api.contest.announcement.ContestAnnouncement;
import judgels.api.contest.announcement.ContestAnnouncementData;
import judgels.api.contest.announcement.ContestAnnouncementStatus;
import judgels.persistence.Model_;
import judgels.persistence.api.OrderDir;
import judgels.persistence.api.Page;
import judgels.persistence.dao.ContestAnnouncementDao;
import judgels.persistence.dao.ContestAnnouncementDao.ContestAnnouncementQueryBuilder;
import judgels.persistence.model.ContestAnnouncementModel;

public class ContestAnnouncementStore {
    private final ContestAnnouncementDao announcementDao;

    @Inject
    public ContestAnnouncementStore(ContestAnnouncementDao announcementDao) {
        this.announcementDao = announcementDao;
    }

    public ContestAnnouncement createAnnouncement(String contestJid, ContestAnnouncementData data) {
        ContestAnnouncementModel model = new ContestAnnouncementModel();
        toModel(contestJid, data, model);
        return fromModel(announcementDao.insert(model));
    }

    public Optional<ContestAnnouncement> getAnnouncement(String contestJid, String announcementJid) {
        return announcementDao.selectByContestJidAndAnnouncementJid(contestJid, announcementJid)
                .map(ContestAnnouncementStore::fromModel);
    }

    public Page<ContestAnnouncement> getAnnouncements(String contestJid, Optional<String> statusFilter, int pageNumber, int pageSize) {
        ContestAnnouncementQueryBuilder query = announcementDao.selectByContestJid(contestJid);

        if (statusFilter.isPresent()) {
            query.whereStatusIs(statusFilter.get());
        }

        return query
                .orderBy(Model_.UPDATED_AT, OrderDir.DESC)
                .paged(pageNumber, pageSize)
                .mapPage(p -> Lists.transform(p, ContestAnnouncementStore::fromModel));
    }

    public ContestAnnouncement updateAnnouncement(String contestJid, String announcementJid, ContestAnnouncementData data) {
        ContestAnnouncementModel model = announcementDao.selectByContestJidAndAnnouncementJid(contestJid, announcementJid).get();
        toModel(contestJid, data, model);
        return fromModel(announcementDao.update(model));
    }

    private static ContestAnnouncement fromModel(ContestAnnouncementModel model) {
        return new ContestAnnouncement.Builder()
                .id(model.id)
                .jid(model.jid)
                .userJid(model.createdBy)
                .title(model.title)
                .content(model.content)
                .status(ContestAnnouncementStatus.valueOf(model.status))
                .updatedTime(model.updatedAt)
                .build();
    }

    private static void toModel(String contestJid, ContestAnnouncementData data, ContestAnnouncementModel model) {
        model.contestJid = contestJid;
        model.title = data.getTitle();
        model.content = data.getContent();
        model.status = data.getStatus().name();
    }
}
