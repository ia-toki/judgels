package judgels.persistence.dao;

import jakarta.inject.Inject;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import judgels.persistence.DaoData;
import judgels.persistence.JudgelsDao;
import judgels.persistence.QueryBuilder;
import judgels.persistence.model.UserModel;
import judgels.persistence.model.UserModel_;
import org.hibernate.Session;

public class UserDao extends JudgelsDao<UserModel> {
    @Inject
    public UserDao(DaoData data) {
        super(data);
    }

    @Override
    public UserQueryBuilder select() {
        return new UserQueryBuilder(currentSession());
    }

    public Optional<UserModel> selectByUsername(String username) {
        return select().where(columnEq(UserModel_.username, username)).unique();
    }

    public Optional<UserModel> selectByEmail(String email) {
        return select().where(columnEq(UserModel_.email, email)).unique();
    }

    public List<UserModel> selectAllByUsernames(Collection<String> usernames) {
        return select().where(columnIn(UserModel_.username, usernames)).all();
    }

    public static class UserQueryBuilder extends QueryBuilder<UserModel> {
        UserQueryBuilder(Session currentSession) {
            super(currentSession, UserModel.class);
        }

        public UserQueryBuilder whereTermsMatch(String term) {
            where(columnLike(UserModel_.username, term));
            return this;
        }
    }
}
