package judgels.persistence.dao;

import jakarta.inject.Inject;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import judgels.api.user.role.UserRole;
import judgels.persistence.DaoData;
import judgels.persistence.JudgelsModel_;
import judgels.persistence.UnmodifiableDao;
import judgels.persistence.UnmodifiableModel_;
import judgels.persistence.api.OrderDir;
import judgels.persistence.api.Page;
import judgels.persistence.model.UserModel;
import judgels.persistence.model.UserModel_;
import judgels.persistence.model.UserRoleModel;
import judgels.persistence.model.UserRoleModel_;

public class UserRoleDao extends UnmodifiableDao<UserRoleModel> {
    @Inject
    public UserRoleDao(DaoData data) {
        super(data);
    }

    public List<UserRoleModel> selectAllByUserJids(Collection<String> userJids) {
        return select()
                .where(columnIn(UserRoleModel_.userJid, userJids))
                .orderBy(UnmodifiableModel_.ID, OrderDir.ASC)
                .all();
    }

    public Page<String> selectPagedUserJidsByRoles(Set<UserRole> roles, String term, int pageNumber, int pageSize) {
        List<String> roleNames = roles.stream().map(UserRole::name).toList();
        if (roleNames.isEmpty()) {
            return new Page.Builder<String>().totalCount(0).pageNumber(pageNumber).pageSize(pageSize).build();
        }

        CriteriaBuilder cb = currentSession().getCriteriaBuilder();

        CriteriaQuery<String> cq = cb.createQuery(String.class);
        Root<UserRoleModel> root = cq.from(getEntityClass());
        cq.select(root.get(UserRoleModel_.userJid));
        cq.where(byRolesAndTerm(cb, cq, root, roleNames, term));
        cq.groupBy(root.get(UserRoleModel_.userJid));
        cq.orderBy(cb.desc(cb.max(root.get(UnmodifiableModel_.id))));
        List<String> userJids = currentSession().createQuery(cq)
                .setFirstResult((pageNumber - 1) * pageSize)
                .setMaxResults(pageSize)
                .getResultList();

        CriteriaQuery<Long> countCq = cb.createQuery(Long.class);
        Root<UserRoleModel> countRoot = countCq.from(getEntityClass());
        countCq.select(cb.countDistinct(countRoot.get(UserRoleModel_.userJid)));
        countCq.where(byRolesAndTerm(cb, countCq, countRoot, roleNames, term));
        long totalCount = currentSession().createQuery(countCq).getSingleResult();

        return new Page.Builder<String>()
                .totalCount((int) totalCount)
                .page(userJids)
                .pageNumber(pageNumber)
                .pageSize(pageSize)
                .build();
    }

    private static Predicate byRolesAndTerm(
            CriteriaBuilder cb,
            CriteriaQuery<?> cq,
            Root<UserRoleModel> root,
            List<String> roleNames,
            String term) {

        Predicate holdsAnyRole = root.get(UserRoleModel_.role).in(roleNames);
        if (term.isEmpty()) {
            return holdsAnyRole;
        }

        Subquery<String> matchingJids = cq.subquery(String.class);
        Root<UserModel> userRoot = matchingJids.from(UserModel.class);
        matchingJids.select(userRoot.get(JudgelsModel_.jid));
        matchingJids.where(cb.like(userRoot.get(UserModel_.username), "%" + term + "%"));

        return cb.and(holdsAnyRole, root.get(UserRoleModel_.userJid).in(matchingJids));
    }

    public List<UserRoleModel> selectAllByUserJid(String userJid) {
        return select()
                .where(columnEq(UserRoleModel_.userJid, userJid))
                .orderBy(UnmodifiableModel_.ID, OrderDir.ASC)
                .all();
    }

    public List<UserRoleModel> selectAllByRole(UserRole role) {
        return select()
                .where(columnEq(UserRoleModel_.role, role.name()))
                .orderBy(UnmodifiableModel_.ID, OrderDir.ASC)
                .all();
    }
}
