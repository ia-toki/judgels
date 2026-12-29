package judgels.contest.module;

import static judgels.api.contest.module.ContestModuleType.CLARIFICATION;
import static judgels.api.contest.module.ContestModuleType.CLARIFICATION_TIME_LIMIT;
import static judgels.api.contest.module.ContestModuleType.DIVISION;
import static judgels.api.contest.module.ContestModuleType.EDITORIAL;
import static judgels.api.contest.module.ContestModuleType.EXTERNAL_SCOREBOARD;
import static judgels.api.contest.module.ContestModuleType.FILE;
import static judgels.api.contest.module.ContestModuleType.FROZEN_SCOREBOARD;
import static judgels.api.contest.module.ContestModuleType.HIDDEN;
import static judgels.api.contest.module.ContestModuleType.MERGED_SCOREBOARD;
import static judgels.api.contest.module.ContestModuleType.PAUSE;
import static judgels.api.contest.module.ContestModuleType.REGISTRATION;
import static judgels.api.contest.module.ContestModuleType.SCOREBOARD;
import static judgels.api.contest.module.ContestModuleType.VIRTUAL;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.Maps;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.io.IOException;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import judgels.api.contest.ContestStyle;
import judgels.api.contest.module.BundleStyleModuleConfig;
import judgels.api.contest.module.ClarificationTimeLimitModuleConfig;
import judgels.api.contest.module.ContestModuleType;
import judgels.api.contest.module.ContestModulesConfig;
import judgels.api.contest.module.DivisionModuleConfig;
import judgels.api.contest.module.EditorialModuleConfig;
import judgels.api.contest.module.ExternalScoreboardModuleConfig;
import judgels.api.contest.module.FrozenScoreboardModuleConfig;
import judgels.api.contest.module.GcjStyleModuleConfig;
import judgels.api.contest.module.IcpcStyleModuleConfig;
import judgels.api.contest.module.IoiStyleModuleConfig;
import judgels.api.contest.module.MergedScoreboardModuleConfig;
import judgels.api.contest.module.ScoreboardModuleConfig;
import judgels.api.contest.module.StyleModuleConfig;
import judgels.api.contest.module.TrocStyleModuleConfig;
import judgels.api.contest.module.VirtualModuleConfig;
import judgels.persistence.dao.ContestModuleDao;
import judgels.persistence.dao.ContestStyleDao;
import judgels.persistence.model.ContestModuleModel;
import judgels.persistence.model.ContestStyleModel;

@Singleton
public class ContestModuleStore {
    private static final Map<ContestModuleType, Object> DEFAULT_CONFIGS = Maps.immutableEnumMap(
            new ImmutableMap.Builder<ContestModuleType, Object>()
                    .put(CLARIFICATION_TIME_LIMIT, ClarificationTimeLimitModuleConfig.DEFAULT)
                    .put(DIVISION, DivisionModuleConfig.DEFAULT)
                    .put(EDITORIAL, EditorialModuleConfig.DEFAULT)
                    .put(EXTERNAL_SCOREBOARD, ExternalScoreboardModuleConfig.DEFAULT)
                    .put(FROZEN_SCOREBOARD, FrozenScoreboardModuleConfig.DEFAULT)
                    .put(MERGED_SCOREBOARD, MergedScoreboardModuleConfig.DEFAULT)
                    .put(SCOREBOARD, ScoreboardModuleConfig.DEFAULT)
                    .put(VIRTUAL, VirtualModuleConfig.DEFAULT)
                    .build());

    private static final Set<ContestModuleType> ALWAYS_ENABLED_MODULES = ImmutableSet.of(SCOREBOARD);

    private final ContestStyleDao styleDao; // TODO(fushar): put style config in module store as well
    private final ContestModuleDao moduleDao;
    private final ObjectMapper mapper;

    @Inject
    public ContestModuleStore(
            ContestStyleDao styleDao,
            ContestModuleDao moduleDao,
            ObjectMapper mapper) {

        this.styleDao = styleDao;
        this.moduleDao = moduleDao;
        this.mapper = mapper;
    }

    public Set<ContestModuleType> getEnabledModules(String contestJid) {
        return moduleDao.selectByContestJid(contestJid)
                .whereEnabled()
                .all()
                .stream()
                .filter(model -> isValidModuleType(model.name))
                .map(model -> ContestModuleType.valueOf(model.name))
                .filter(type -> !ALWAYS_ENABLED_MODULES.contains(type))
                .collect(Collectors.toSet());
    }

    public void enableModule(String contestJid, ContestModuleType type) {
        Optional<ContestModuleModel> maybeModel = moduleDao.selectByContestJidAndType(contestJid, type);
        if (maybeModel.isPresent()) {
            ContestModuleModel model = maybeModel.get();
            model.enabled = true;
            moduleDao.update(model);
        } else {
            upsertModule(contestJid, type, DEFAULT_CONFIGS.getOrDefault(type, Collections.emptyMap()));
        }
    }

    public void disableModule(String contestJid, ContestModuleType type) {
        Optional<ContestModuleModel> maybeModel = moduleDao.selectByContestJidAndType(contestJid, type);
        if (maybeModel.isPresent()) {
            ContestModuleModel model = maybeModel.get();
            model.enabled = false;
            moduleDao.update(model);
        }
    }

    public ContestModulesConfig getConfig(String contestJid, ContestStyle contestStyle) {
        ContestModulesConfig.Builder config = new ContestModulesConfig.Builder()
                .scoreboard(getScoreboardModuleConfig(contestJid))
                .clarificationTimeLimit(getClarificationTimeLimitModuleConfig(contestJid))
                .division(getDivisionModuleConfig(contestJid))
                .editorial(getEditorialModuleConfig(contestJid))
                .externalScoreboard(getExternalScoreboardModuleConfig(contestJid))
                .frozenScoreboard(getFrozenScoreboardModuleConfig(contestJid))
                .mergedScoreboard(getMergedScoreboardModuleConfig(contestJid))
                .virtual(getVirtualModuleConfig(contestJid));

        if (contestStyle == ContestStyle.TROC) {
            config.trocStyle(getTrocStyleModuleConfig(contestJid));
        } else if (contestStyle == ContestStyle.IOI) {
            config.ioiStyle(getIoiStyleModuleConfig(contestJid));
        } else if (contestStyle == ContestStyle.ICPC) {
            config.icpcStyle(getIcpcStyleModuleConfig(contestJid));
        } else if (contestStyle == ContestStyle.GCJ) {
            config.gcjStyle(getGcjStyleModuleConfig(contestJid));
        } else if (contestStyle == ContestStyle.BUNDLE) {
            config.bundleStyle(getBundleStyleModuleConfig(contestJid));
        } else {
            throw new IllegalArgumentException();
        }

        return config.build();
    }

    public void upsertConfig(String contestJid, ContestModulesConfig config) {
        config.getTrocStyle().ifPresent(c -> upsertTrocStyleModule(contestJid, c));
        config.getIcpcStyle().ifPresent(c -> upsertIcpcStyleModule(contestJid, c));
        config.getIoiStyle().ifPresent(c -> upsertIoiStyleModule(contestJid, c));
        config.getGcjStyle().ifPresent(c -> upsertGcjStyleModule(contestJid, c));
        config.getBundleStyle().ifPresent(c -> upsertBundleStyleModule(contestJid, c));

        config.getScoreboard().ifPresent(c -> upsertScoreboardModule(contestJid, c));

        config.getClarificationTimeLimit().ifPresent(c -> upsertClarificationTimeLimitModule(contestJid, c));
        config.getDivision().ifPresent(c -> upsertDivisionModule(contestJid, c));
        config.getEditorial().ifPresent(c -> upsertEditorialModule(contestJid, c));
        config.getExternalScoreboard().ifPresent(c -> upsertExternalScoreboardModule(contestJid, c));
        config.getFrozenScoreboard().ifPresent(c -> upsertFrozenScoreboardModule(contestJid, c));
        config.getMergedScoreboard().ifPresent(c -> upsertMergedScoreboardModule(contestJid, c));
        config.getVirtual().ifPresent(c -> upsertVirtualModule(contestJid, c));
    }

    /** Stores the default config of the style, for a contest that has no style config yet. */
    public void setUpStyleModule(String contestJid, ContestStyle contestStyle) {
        upsertStyleConfig(contestJid, getStyleModuleConfig(contestJid, contestStyle));
    }

    public void upsertTrocStyleModule(String contestJid, TrocStyleModuleConfig config) {
        upsertStyleConfig(contestJid, config);
    }

    public void upsertIoiStyleModule(String contestJid, IoiStyleModuleConfig config) {
        upsertStyleConfig(contestJid, config);
    }

    public void upsertIcpcStyleModule(String contestJid, IcpcStyleModuleConfig config) {
        upsertStyleConfig(contestJid, config);
    }

    public void upsertGcjStyleModule(String contestJid, GcjStyleModuleConfig config) {
        upsertStyleConfig(contestJid, config);
    }

    public void upsertBundleStyleModule(String contestJid, BundleStyleModuleConfig config) {
        upsertStyleConfig(contestJid, config);
    }

    public StyleModuleConfig getStyleModuleConfig(String contestJid, ContestStyle contestStyle) {
        if (contestStyle == ContestStyle.TROC) {
            return getTrocStyleModuleConfig(contestJid);
        } else if (contestStyle == ContestStyle.IOI) {
            return getIoiStyleModuleConfig(contestJid);
        } else if (contestStyle == ContestStyle.ICPC) {
            return getIcpcStyleModuleConfig(contestJid);
        } else if (contestStyle == ContestStyle.GCJ) {
            return getGcjStyleModuleConfig(contestJid);
        } else if (contestStyle == ContestStyle.BUNDLE) {
            return getBundleStyleModuleConfig(contestJid);
        } else {
            throw new IllegalArgumentException();
        }
    }

    public TrocStyleModuleConfig getTrocStyleModuleConfig(String contestJid) {
        return getStyleConfig(contestJid, TrocStyleModuleConfig.class)
                .orElse(new TrocStyleModuleConfig.Builder().build());
    }

    public IcpcStyleModuleConfig getIcpcStyleModuleConfig(String contestJid) {
        return getStyleConfig(contestJid, IcpcStyleModuleConfig.class)
                .orElse(new IcpcStyleModuleConfig.Builder().build());
    }

    public IoiStyleModuleConfig getIoiStyleModuleConfig(String contestJid) {
        return getStyleConfig(contestJid, IoiStyleModuleConfig.class)
                .orElse(new IoiStyleModuleConfig.Builder().build());
    }

    public GcjStyleModuleConfig getGcjStyleModuleConfig(String contestJid) {
        return getStyleConfig(contestJid, GcjStyleModuleConfig.class)
                .orElse(new GcjStyleModuleConfig.Builder().build());
    }

    public BundleStyleModuleConfig getBundleStyleModuleConfig(String contestJid) {
        return getStyleConfig(contestJid, BundleStyleModuleConfig.class)
                .orElse(new BundleStyleModuleConfig.Builder().build());
    }

    public void upsertClarificationTimeLimitModule(String contestJid, ClarificationTimeLimitModuleConfig config) {
        upsertModule(contestJid, CLARIFICATION_TIME_LIMIT, config);
    }

    public void upsertDivisionModule(String contestJid, DivisionModuleConfig config) {
        upsertModule(contestJid, DIVISION, config);
    }

    public void upsertEditorialModule(String contestJid, EditorialModuleConfig config) {
        upsertModule(contestJid, EDITORIAL, config);
    }

    public void upsertExternalScoreboardModule(String contestJid, ExternalScoreboardModuleConfig config) {
        upsertModule(contestJid, EXTERNAL_SCOREBOARD, config);
    }

    public void upsertFileModule(String contestJid) {
        upsertModule(contestJid, FILE, Collections.emptyMap());
    }

    public void upsertFrozenScoreboardModule(String contestJid, FrozenScoreboardModuleConfig config) {
        upsertModule(contestJid, FROZEN_SCOREBOARD, config);
    }

    public void upsertMergedScoreboardModule(String contestJid, MergedScoreboardModuleConfig config) {
        upsertModule(contestJid, MERGED_SCOREBOARD, config);
    }

    public void upsertHiddenModule(String contestJid) {
        upsertModule(contestJid, HIDDEN, Collections.emptyMap());
    }

    public void upsertPausedModule(String contestJid) {
        upsertModule(contestJid, PAUSE, Collections.emptyMap());
    }

    public void disablePausedModule(String contestJid) {
        disableModule(contestJid, PAUSE);
    }

    public void upsertRegistrationModule(String contestJid) {
        upsertModule(contestJid, REGISTRATION, Collections.emptyMap());
    }

    public void upsertScoreboardModule(String contestJid, ScoreboardModuleConfig config) {
        upsertModule(contestJid, SCOREBOARD, config);
    }

    public void upsertVirtualModule(String contestJid, VirtualModuleConfig config) {
        upsertModule(contestJid, VIRTUAL, config);
    }

    public boolean hasClarificationModule(String contestJid) {
        return moduleDao.selectEnabledByContestJidAndType(contestJid, CLARIFICATION).isPresent();
    }

    public Optional<ClarificationTimeLimitModuleConfig> getClarificationTimeLimitModuleConfig(String contestJid) {
        return getModuleConfig(contestJid, CLARIFICATION_TIME_LIMIT, ClarificationTimeLimitModuleConfig.class);
    }

    public Optional<DivisionModuleConfig> getDivisionModuleConfig(String contestJid) {
        return getModuleConfig(contestJid, DIVISION, DivisionModuleConfig.class);
    }

    public Optional<EditorialModuleConfig> getEditorialModuleConfig(String contestJid) {
        return getModuleConfig(contestJid, EDITORIAL, EditorialModuleConfig.class);
    }

    public Optional<ExternalScoreboardModuleConfig> getExternalScoreboardModuleConfig(String contestJid) {
        return getModuleConfig(contestJid, EXTERNAL_SCOREBOARD, ExternalScoreboardModuleConfig.class);
    }

    public boolean hasEditorialModule(String contestJid) {
        return moduleDao.selectEnabledByContestJidAndType(contestJid, EDITORIAL).isPresent();
    }

    public boolean hasFileModule(String contestJid) {
        return moduleDao.selectEnabledByContestJidAndType(contestJid, FILE).isPresent();
    }

    public Optional<FrozenScoreboardModuleConfig> getFrozenScoreboardModuleConfig(String contestJid) {
        return getModuleConfig(contestJid, FROZEN_SCOREBOARD, FrozenScoreboardModuleConfig.class);
    }

    public Optional<MergedScoreboardModuleConfig> getMergedScoreboardModuleConfig(String contestJid) {
        return getModuleConfig(contestJid, MERGED_SCOREBOARD, MergedScoreboardModuleConfig.class);
    }

    public boolean hasHiddenModule(String contestJid) {
        return moduleDao.selectEnabledByContestJidAndType(contestJid, HIDDEN).isPresent();
    }

    public boolean hasPausedModule(String contestJid) {
        return moduleDao.selectEnabledByContestJidAndType(contestJid, PAUSE).isPresent();
    }

    public boolean hasRegistrationModule(String contestJid) {
        return moduleDao.selectEnabledByContestJidAndType(contestJid, REGISTRATION).isPresent();
    }

    public ScoreboardModuleConfig getScoreboardModuleConfig(String contestJid) {
        return getModuleConfig(contestJid, SCOREBOARD, ScoreboardModuleConfig.class)
                .orElse(ScoreboardModuleConfig.DEFAULT);
    }

    public Optional<VirtualModuleConfig> getVirtualModuleConfig(String contestJid) {
        return getModuleConfig(contestJid, VIRTUAL, VirtualModuleConfig.class);
    }

    private void upsertModule(String contestJid, ContestModuleType type, Object config) {
        Optional<ContestModuleModel> maybeModel = moduleDao.selectByContestJidAndType(contestJid, type);
        if (maybeModel.isPresent()) {
            ContestModuleModel model = maybeModel.get();
            toModel(contestJid, type, config, model);
            moduleDao.update(model);
        } else {
            ContestModuleModel model = new ContestModuleModel();
            toModel(contestJid, type, config, model);
            moduleDao.insert(model);
        }
    }

    private void toModel(String contestJid, ContestModuleType type, Object config, ContestModuleModel model) {
        model.contestJid = contestJid;
        model.name = type.name();
        model.enabled = true;

        try {
            model.config = mapper.writeValueAsString(config);
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }
    }

    private void upsertStyleConfig(String contestJid, Object config) {
        Optional<ContestStyleModel> maybeModel = styleDao.selectByContestJid(contestJid);
        if (maybeModel.isPresent()) {
            ContestStyleModel model = maybeModel.get();
            try {
                model.config = mapper.writeValueAsString(config);
            } catch (JsonProcessingException e) {
                throw new RuntimeException(e);
            }
            styleDao.update(model);
        } else {
            ContestStyleModel model = new ContestStyleModel();
            model.contestJid = contestJid;
            try {
                model.config = mapper.writeValueAsString(config);
            } catch (JsonProcessingException e) {
                throw new RuntimeException(e);
            }
            styleDao.insert(model);
        }
    }

    private <T> Optional<T> getStyleConfig(String contestJid, Class<T> configClass) {
        return styleDao.selectByContestJid(contestJid)
                .map(model -> parseConfig(model.config, configClass));
    }

    @SuppressWarnings("unchecked")
    private <T> Optional<T> getModuleConfig(String contestJid, ContestModuleType module, Class<T> configClass) {
        return moduleDao.selectEnabledByContestJidAndType(contestJid, module)
                .map(model -> parseConfig(model.config, configClass));
    }

    private <T> T parseConfig(String config, Class<T> clazz) {
        try {
            return mapper.readValue(config, clazz);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private static boolean isValidModuleType(String type) {
        try {
            ContestModuleType.valueOf(type);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
