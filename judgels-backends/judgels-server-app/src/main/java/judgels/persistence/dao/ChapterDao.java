package judgels.persistence.dao;

import jakarta.inject.Inject;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import judgels.persistence.DaoData;
import judgels.persistence.JudgelsDao;
import judgels.persistence.model.ChapterModel;
import judgels.persistence.model.ChapterModel_;

public class ChapterDao extends JudgelsDao<ChapterModel> {
    @Inject
    public ChapterDao(DaoData data) {
        super(data);
    }

    public Optional<ChapterModel> selectBySlug(String chapterSlug) {
        return select().where(columnEq(ChapterModel_.slug, chapterSlug)).unique();
    }

    public List<ChapterModel> selectAllBySlugs(Collection<String> chapterSlugs) {
        return select().where(columnIn(ChapterModel_.slug, chapterSlugs)).all();
    }
}
