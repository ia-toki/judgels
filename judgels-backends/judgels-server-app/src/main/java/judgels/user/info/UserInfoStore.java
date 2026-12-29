package judgels.user.info;

import static com.google.common.base.Strings.emptyToNull;

import jakarta.inject.Inject;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import judgels.api.user.info.UserInfo;
import judgels.persistence.dao.UserInfoDao;
import judgels.persistence.model.UserInfoModel;

public class UserInfoStore {
    private final UserInfoDao profileDao;

    @Inject
    public UserInfoStore(UserInfoDao profileDao) {
        this.profileDao = profileDao;
    }

    public UserInfo getInfo(String userJid) {
        return profileDao.selectByUserJid(userJid)
                .map(UserInfoStore::fromModel)
                .orElse(new UserInfo.Builder().build());
    }

    public Map<String, UserInfo> getInfos(Collection<String> userJids) {
        return profileDao.selectAllByUserJids(userJids)
                .stream()
                .collect(Collectors.toMap(m -> m.userJid, UserInfoStore::fromModel));
    }

    /** Keeps the fields that are absent from the profile, and clears those that are empty strings. */
    public UserInfo upsertInfo(String userJid, UserInfo profile) {
        Optional<UserInfoModel> maybeModel = profileDao.selectByUserJid(userJid);
        if (maybeModel.isPresent()) {
            UserInfoModel model = maybeModel.get();
            toModel(userJid, profile, model);
            return fromModel(profileDao.update(model));
        } else {
            UserInfoModel model = new UserInfoModel();
            toModel(userJid, profile, model);
            return fromModel(profileDao.insert(model));
        }
    }

    private static void toModel(String userJid, UserInfo profile, UserInfoModel model) {
        model.userJid = userJid;
        profile.getName().ifPresent(name -> model.name = emptyToNull(name));
        profile.getGender().ifPresent(gender -> model.gender = emptyToNull(gender));
        profile.getCountry().ifPresent(country -> model.country = emptyToNull(country));
        profile.getHomeAddress().ifPresent(homeAddress -> model.homeAddress = emptyToNull(homeAddress));
        profile.getInstitutionName().ifPresent(institutionName -> model.institutionName = emptyToNull(institutionName));
        profile.getInstitutionCountry().ifPresent(institutionCountry -> model.institutionCountry = emptyToNull(institutionCountry));
        profile.getInstitutionProvince().ifPresent(institutionProvince -> model.institutionProvince = emptyToNull(institutionProvince));
        profile.getInstitutionCity().ifPresent(institutionCity -> model.institutionCity = emptyToNull(institutionCity));
        profile.getShirtSize().ifPresent(shirtSize -> model.shirtSize = emptyToNull(shirtSize));
    }

    private static UserInfo fromModel(UserInfoModel model) {
        return new UserInfo.Builder()
                .name(Optional.ofNullable(model.name))
                .gender(Optional.ofNullable(model.gender))
                .country(Optional.ofNullable(model.country))
                .homeAddress(Optional.ofNullable(model.homeAddress))
                .institutionName(Optional.ofNullable(model.institutionName))
                .institutionCountry(Optional.ofNullable(model.institutionCountry))
                .institutionProvince(Optional.ofNullable(model.institutionProvince))
                .institutionCity(Optional.ofNullable(model.institutionCity))
                .shirtSize(Optional.ofNullable(model.shirtSize))
                .build();
    }
}
