package judgels.catalog;

import static com.google.common.base.Preconditions.checkArgument;
import static judgels.core.JudgelsRequestChecks.checkRequired;

import java.util.Set;

/** Checks the language that a request gives for a statement, an editorial or an item. */
public class CatalogLanguages {
    private CatalogLanguages() {}

    public static void checkLanguageValid(String language) {
        checkArgument(WorldLanguageRegistry.getInstance().getLanguages().containsKey(language),
                "Unknown language: '%s'. It must be a code such as en-US or id-ID.", language);
    }

    public static void checkLanguageNotAdded(String language, Set<String> availableLanguages) {
        checkArgument(!availableLanguages.contains(language), "Language '%s' is already added.", language);
    }

    public static void checkLanguageAvailable(String language, Set<String> availableLanguages) {
        checkArgument(availableLanguages.contains(language),
                "Language '%s' is not added. Available: %s.", language, String.join(", ", availableLanguages));
    }

    public static void checkLanguageEnabled(String language, Set<String> enabledLanguages) {
        checkRequired("language", language);
        checkArgument(enabledLanguages.contains(language),
                "Language '%s' is not enabled. Enabled: %s.", language, String.join(", ", enabledLanguages));
    }

    public static void checkLanguageNotDefault(String language, String defaultLanguage) {
        checkArgument(!language.equals(defaultLanguage),
                "Language '%s' is the default one, so it cannot be disabled.", language);
    }
}
