package judgels.catalog.problem.bundle;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Path;
import judgels.catalog.problem.BaseProblemStore;
import judgels.core.fs.FileSystem;
import judgels.core.git.Git;

public abstract class BaseBundleProblemStore extends BaseProblemStore {
    protected BaseBundleProblemStore(ObjectMapper mapper, FileSystem problemFs, Git problemGit) {
        super(mapper, problemFs, problemGit);
    }

    protected Path getItemsDirPath(String userJid, String problemJid) {
        return getRootDirPath(userJid, problemJid).resolve("items");
    }

    protected Path getItemsConfigFilePath(String userJid, String problemJid) {
        return getItemsDirPath(userJid, problemJid).resolve("items.json");
    }

    protected Path getItemDirPath(String userJid, String problemJid, String itemJid) {
        return getItemsDirPath(userJid, problemJid).resolve(itemJid);
    }

    protected Path getItemConfigFilePath(String userJid, String problemJid, String itemJid, String language) {
        return getItemDirPath(userJid, problemJid, itemJid).resolve(language + ".json");
    }
}
