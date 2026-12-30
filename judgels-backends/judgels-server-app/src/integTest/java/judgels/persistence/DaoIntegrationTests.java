package judgels.persistence;

import static judgels.persistence.TestClock.NOW;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import judgels.persistence.api.OrderDir;
import judgels.persistence.api.Page;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@WithHibernateSession(models = {ExampleModel.class})
class DaoIntegrationTests {
    private TestClock clock;
    private TestActorProvider actorProvider;
    private ExampleDao dao;

    @BeforeEach
    void before(SessionFactory sessionFactory) {
        clock = new TestClock();
        actorProvider = new TestActorProvider("actor1", "ip1");
        dao = new ExampleDao(sessionFactory, clock, actorProvider);
    }

    @Test
    void crud_flow() {
        assertThat(dao.selectById(1)).isEmpty();

        insertModel("value1");
        ExampleModel model1 = dao.selectById(1).orElseThrow();
        assertFirstModel(model1, "value1", "actor1", NOW, "ip1");

        clock.tick(Duration.ofSeconds(1));
        actorProvider.setJid("actor2");
        actorProvider.setIpAddress("ip2");

        model1.column1 = "value2";
        model1 = dao.update(model1);
        assertFirstModel(model1, "value2", "actor2", NOW.plusSeconds(1), "ip2");

        model1 = dao.selectById(1).orElseThrow();
        assertFirstModel(model1, "value2", "actor2", NOW.plusSeconds(1), "ip2");

        ExampleModel model2 = insertModel("value3");

        assertThat(dao.selectById(1)).isPresent();
        assertThat(dao.selectById(2)).isPresent();
        assertThat(dao.selectById(3)).isEmpty();

        dao.delete(model2);
        assertThat(dao.selectById(2)).isEmpty();
    }

    @Test
    void select_unique() {
        ExampleModel model1 = new ExampleModel();
        model1.column1 = "value1";
        model1.uniqueColumn = "unique1";
        model1.uniqueColumn1 = "a1";
        model1.uniqueColumn2 = "b1";
        dao.insert(model1);

        ExampleModel model2 = new ExampleModel();
        model2.column1 = "value2";
        model2.uniqueColumn = "unique2";
        model2.uniqueColumn1 = "a1";
        model2.uniqueColumn2 = "b2";
        dao.insert(model2);

        ExampleModel model3 = new ExampleModel();
        model3.column1 = "value2";
        model3.uniqueColumn1 = "a2";
        model3.uniqueColumn2 = "b2";
        dao.insert(model3);

        assertThat(dao.selectByUniqueColumn("unique1")).contains(model1);
        assertThat(dao.selectByUniqueColumn("unique2")).contains(model2);
        assertThat(dao.selectByUniqueColumn("value1")).isEmpty();

        assertThat(dao.selectByUniqueColumns("a1", "b1")).contains(model1);
        assertThat(dao.selectByUniqueColumns("a1", "b2")).contains(model2);
        assertThat(dao.selectByUniqueColumns("a2", "b1")).isEmpty();
    }

    @Test
    void select_paged() {
        assertPage(dao.select(), 1, 10, 0);

        ExampleModel model1 = insertModel("value1");
        ExampleModel model2 = insertModel("value2");

        assertPage(dao.select(), 1, 1, 2, model2);
        assertPage(dao.select(), 2, 1, 2, model1);
        assertPage(dao.select(), 1, 2, 2, model2, model1);
        assertPage(dao.select(), 1, 10, 2, model2, model1);
    }

    @Test
    void select_paged_by_columns() {
        ExampleModel model1 = insertModel("a1", "b1");
        ExampleModel model2 = insertModel("a1", "b2");
        ExampleModel model3 = insertModel("a2", "b1");

        ExampleModel model4 = new ExampleModel();
        model4.column1 = "a2";
        model4.column2 = "b1";
        model4.uniqueColumn = "unique";
        dao.insert(model4);

        assertPage(dao.select().whereColumn1Is("a1"), 1, 20, 2, model2, model1);
        assertPage(dao.select().whereColumn2Is("b1"), 1, 20, 3, model4, model3, model1);
        assertPage(dao.select().whereColumn2Is("b2"), 1, 20, 1, model2);
        assertPage(dao.select().whereColumn2Is("b3"), 1, 20, 0);
        assertPage(dao.select().whereColumn1Is("a1").whereColumn2Is("b1"), 1, 20, 1, model1);
        assertPage(dao.select().whereColumn1Is("a2").whereColumn2Is("b1"), 1, 20, 2, model4, model3);
        assertPage(dao.select().whereColumn1Is("a2").whereColumn2Is("b2"), 1, 20, 0);
    }

    @Test
    void select_paged_by_column_in() {
        ExampleModel model1 = insertModel("a", "b", "x");
        ExampleModel model2 = insertModel("b", "a", "x");
        ExampleModel model3 = insertModel("c", "c", "x");
        ExampleModel model4 = insertModel("a", "c", "x");
        ExampleModel model5 = insertModel("a", "e", "y");

        Page<ExampleModel> models = dao.select()
                .whereUniqueColumn1Is("x")
                .whereColumn1In(Set.of("a", "d"))
                .paged(1, 20);
        assertThat(models.getPage()).containsExactly(model4, model1);

        models = dao.select()
                .whereUniqueColumn1Is("x")
                .whereColumn1In(Set.of())
                .paged(1, 20);
        assertThat(models.getPage()).isEmpty();
    }

    @Test
    void select_with_custom_predicates() {
        ExampleModel model1 = insertModel("a", "b", "x");
        ExampleModel model2 = insertModel("b", "a", "x");
        ExampleModel model3 = insertModel("a", "b", "y");

        Optional<ExampleModel> model = dao
                .select()
                .whereUniqueColumn1Is("x")
                .where((cb, cq, root) -> cb.equal(root.get(ExampleModel_.column1), "a"))
                .unique();
        assertThat(model).contains(model1);

        Page<ExampleModel> models = dao
                .select()
                .where((cb, cq, root) -> cb.equal(root.get(ExampleModel_.column1), "a"))
                .paged(1, 20);
        assertThat(models.getTotalCount()).isEqualTo(2);
        assertThat(models.getPage()).containsExactly(model3, model1);
    }

    @Test
    void select_with_order() {
        ExampleModel model1 = insertModel("b");
        ExampleModel model2 = insertModel("a");
        ExampleModel model3 = insertModel("c");
        ExampleModel model4 = insertModel("b");

        List<ExampleModel> models = dao.select().all();
        assertThat(models).containsExactly(model4, model3, model2, model1);

        models = dao
                .select()
                .orderBy(ExampleModel_.COLUMN1, OrderDir.ASC)
                .all();
        assertThat(models).containsExactly(model2, model1, model4, model3);

        models = dao
                .select()
                .orderBy(ExampleModel_.COLUMN1, OrderDir.DESC)
                .all();
        assertThat(models).containsExactly(model3, model4, model1, model2);
    }

    private ExampleModel insertModel(String column1) {
        return insertModel(column1, null);
    }

    private ExampleModel insertModel(String column1, String column2) {
        return insertModel(column1, column2, null);
    }

    private ExampleModel insertModel(String column1, String column2, String uniqueColumn1) {
        ExampleModel model = new ExampleModel();
        model.column1 = column1;
        model.column2 = column2;
        model.uniqueColumn1 = uniqueColumn1;
        return dao.insert(model);
    }

    private static void assertFirstModel(
            ExampleModel model, String column1, String updatedBy, Instant updatedAt, String updatedIp) {

        assertThat(model.id).isEqualTo(1);
        assertThat(model.createdBy).isEqualTo("actor1");
        assertThat(model.createdAt).isEqualTo(NOW);
        assertThat(model.createdIp).isEqualTo("ip1");
        assertThat(model.updatedBy).isEqualTo(updatedBy);
        assertThat(model.updatedAt).isEqualTo(updatedAt);
        assertThat(model.updatedIp).isEqualTo(updatedIp);
        assertThat(model.column1).isEqualTo(column1);
    }

    private static void assertPage(
            QueryBuilder<ExampleModel> query, int pageNumber, int pageSize, int totalCount, ExampleModel... models) {

        Page<ExampleModel> page = query.paged(pageNumber, pageSize);
        assertThat(page.getPageNumber()).isEqualTo(pageNumber);
        assertThat(page.getPageSize()).isEqualTo(pageSize);
        assertThat(page.getTotalCount()).isEqualTo(totalCount);
        assertThat(page.getPage()).containsExactly(models);
    }

    private static class ExampleDao extends Dao<ExampleModel> {
        ExampleDao(SessionFactory sessionFactory, Clock clock, ActorProvider actorProvider) {
            super(new DaoData(sessionFactory, clock, actorProvider));
        }

        public ExampleQueryBuilder select() {
            return new ExampleQueryBuilder(currentSession());
        }

        Optional<ExampleModel> selectByUniqueColumn(String value) {
            return select().where(columnEq(ExampleModel_.uniqueColumn, value)).unique();
        }

        Optional<ExampleModel> selectByUniqueColumns(String value1, String value2) {
            return select()
                    .where(columnEq(ExampleModel_.uniqueColumn1, value1))
                    .where(columnEq(ExampleModel_.uniqueColumn2, value2))
                    .unique();
        }

        private static class ExampleQueryBuilder extends QueryBuilder<ExampleModel> {
            ExampleQueryBuilder(Session currentSession) {
                super(currentSession, ExampleModel.class);
            }

            public ExampleQueryBuilder whereUniqueColumn1Is(String value) {
                where(columnEq(ExampleModel_.uniqueColumn1, value));
                return this;
            }

            public ExampleQueryBuilder whereColumn1Is(String value) {
                where(columnEq(ExampleModel_.column1, value));
                return this;
            }

            public ExampleQueryBuilder whereColumn1In(Collection<String> values) {
                where(columnIn(ExampleModel_.column1, values));
                return this;
            }

            public ExampleQueryBuilder whereColumn2Is(String value) {
                where(columnEq(ExampleModel_.column2, value));
                return this;
            }
        }
    }
}
