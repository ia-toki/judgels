package judgels.setting;

import io.dropwizard.hibernate.UnitOfWork;
import judgels.api.setting.AppSettings;
import judgels.api.setting.AppSettingsUpdateData;
import judgels.api.setting.HomeSettings;
import judgels.api.setting.HomeSettingsUpdateData;
import judgels.api.setting.SettingUpdateData;
import judgels.api.setting.Settings;

public class SettingCreator {
    private final SettingStore settingStore;

    public SettingCreator(SettingStore settingStore) {
        this.settingStore = settingStore;
    }

    @UnitOfWork
    public void initializeSettings() {
        Settings settings = settingStore.getSettings();
        AppSettings app = settings.getApp();
        HomeSettings home = settings.getHome();

        AppSettingsUpdateData.Builder appData = new AppSettingsUpdateData.Builder();
        if (app.getName().isEmpty()) {
            appData.name(AppSettings.DEFAULT_NAME);
        }
        if (app.getSlogan().isEmpty()) {
            appData.slogan(AppSettings.DEFAULT_SLOGAN);
        }

        HomeSettingsUpdateData.Builder homeData = new HomeSettingsUpdateData.Builder();
        if (home.getBanner().isEmpty()) {
            homeData.banner(HomeSettings.DEFAULT_BANNER);
        }

        settingStore.updateSettings(new SettingUpdateData.Builder()
                .app(appData.build())
                .home(homeData.build())
                .build());
    }
}
