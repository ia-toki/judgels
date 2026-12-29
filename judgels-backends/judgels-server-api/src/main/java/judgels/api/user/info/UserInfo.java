package judgels.api.user.info;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.util.Optional;
import judgels.core.api.PartialUpdateData;
import org.immutables.value.Value;

@Value.Immutable
@JsonDeserialize(as = ImmutableUserInfo.class)
public interface UserInfo extends PartialUpdateData {
    Optional<String> getName();
    Optional<String> getGender();
    Optional<String> getCountry();
    Optional<String> getHomeAddress();
    Optional<String> getShirtSize();

    Optional<String> getInstitutionName();
    Optional<String> getInstitutionCity();
    Optional<String> getInstitutionProvince();
    Optional<String> getInstitutionCountry();

    class Builder extends ImmutableUserInfo.Builder {}
}
