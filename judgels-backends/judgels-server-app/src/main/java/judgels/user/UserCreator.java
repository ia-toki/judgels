package judgels.user;

import jakarta.inject.Inject;
import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import judgels.api.user.User;
import judgels.api.user.UserData;
import judgels.api.user.UserUpdateData;
import judgels.api.user.info.UserInfo;
import judgels.core.api.JudgelsApiException;
import judgels.session.SessionStore;
import judgels.user.info.UserInfoStore;
import liquibase.util.csv.CSVReader;

public class UserCreator {
    public static class ImportUsersResult {
        public Optional<String> errorMessage = Optional.empty();
        public List<String> createdUsernames = List.of();
        public List<String> updatedUsernames = List.of();
    }

    private final UserStore userStore;
    private final UserInfoStore infoStore;
    private final SessionStore sessionStore;

    @Inject
    public UserCreator(UserStore userStore, UserInfoStore infoStore, SessionStore sessionStore) {
        this.userStore = userStore;
        this.infoStore = infoStore;
        this.sessionStore = sessionStore;
    }

    public ImportUsersResult importUsers(String csv) throws IOException {
        ImportUsersResult result = new ImportUsersResult();

        CSVReader reader = new CSVReader(new StringReader(csv));
        String[] header = reader.readNext();
        if (header == null) {
            result.errorMessage = Optional.of("Missing headers.");
            return result;
        }

        Map<String, Integer> headerMap = new HashMap<>();
        for (int i = 0; i < header.length; i++) {
            headerMap.put(header[i], i);
        }


        for (String optionalHeader : headerMap.keySet()) {
            if (!Set.of("jid", "username", "password", "email", "name", "country", "institution_name", "institution_city", "institution_province").contains(optionalHeader)) {
                result.errorMessage = Optional.of("'" + optionalHeader + "' header is not allowed.");
                return result;
            }
        }

        if (!headerMap.containsKey("jid") && !headerMap.containsKey("username")) {
            result.errorMessage = Optional.of("Either 'jid' or 'username' header (or both) must be present.");
            return result;
        }

        result.createdUsernames = new ArrayList<>();
        result.updatedUsernames = new ArrayList<>();

        // Rows are numbered as in a spreadsheet, where the header is row 1.
        int row = 1;
        while (true) {
            String[] line = reader.readNext();
            if (line == null) {
                break;
            }
            row++;

            if (line.length < header.length) {
                result.errorMessage = Optional.of("Row " + row + ": expected " + header.length + " columns but found " + line.length + ".");
                return result;
            }

            User user;
            Optional<User> existingUser;
            Optional<String> jid = getCsvValue(headerMap, line, "jid");
            Optional<String> username = getCsvValue(headerMap, line, "username");
            Optional<String> password = getCsvValue(headerMap, line, "password");
            Optional<String> email = getCsvValue(headerMap, line, "email");

            if (jid.isPresent()) {
                existingUser = userStore.getUserByJid(jid.get());
            } else {
                existingUser = userStore.getUserByUsername(username.get());
            }

            if (existingUser.isPresent()) {
                UserUpdateData data = new UserUpdateData.Builder()
                        .username(username)
                        .password(password)
                        .email(email)
                        .build();

                try {
                    user = userStore.updateUser(existingUser.get().getJid(), data);
                } catch (JudgelsApiException e) {
                    result.errorMessage = Optional.of(getRowErrorMessage(row, e));
                    return result;
                }
                result.updatedUsernames.add(user.getUsername());
            } else {
                String key = jid.orElse(username.orElse(""));

                if (!username.isPresent()) {
                    result.errorMessage = Optional.of("User '" + key + "' not found but cannot be created because the 'username' header is missing.");
                    return result;
                }
                if (!password.isPresent()) {
                    result.errorMessage = Optional.of("User '" + key + "' not found but cannot be created because the 'password' header is missing.");
                    return result;
                }
                if (!email.isPresent()) {
                    result.errorMessage = Optional.of("User '" + key + "' not found but cannot be created because the 'email' header is missing.");
                    return result;
                }

                UserData data = new UserData.Builder()
                        .username(username.get())
                        .password(password.get())
                        .email(email.get())
                        .build();

                try {
                    user = jid.isPresent()
                            ? userStore.createUserWithJid(jid.get(), data)
                            : userStore.createUser(data);
                } catch (JudgelsApiException e) {
                    result.errorMessage = Optional.of(getRowErrorMessage(row, e));
                    return result;
                }
                result.createdUsernames.add(username.get());
            }

            UserInfo.Builder info = new UserInfo.Builder();
            getCsvValue(headerMap, line, "name").ifPresent(info::name);
            getCsvValue(headerMap, line, "country").ifPresent(info::country);
            getCsvValue(headerMap, line, "institution_name").ifPresent(info::institutionName);
            getCsvValue(headerMap, line, "institution_city").ifPresent(info::institutionCity);
            getCsvValue(headerMap, line, "institution_province").ifPresent(info::institutionProvince);
            infoStore.upsertInfo(user.getJid(), info.build());

            if (headerMap.containsKey("password")) {
                sessionStore.deleteSessionsByUserJid(user.getJid());
            }
        }
        return result;
    }

    private static String getRowErrorMessage(int row, JudgelsApiException e) {
        String reason = switch (e.getMessage()) {
            case UserErrors.INVALID_USERNAME ->
                    "username '" + e.getArgs().get("username") + "' is invalid; it must contain between 3 and 20 alphanumeric characters, dots, or underscores.";
            case UserErrors.USERNAME_ALREADY_EXISTS ->
                    "username '" + e.getArgs().get("username") + "' already exists.";
            case UserErrors.EMAIL_ALREADY_EXISTS ->
                    "email '" + e.getArgs().get("email") + "' already exists.";
            case UserErrors.INVALID_EMAIL ->
                    "email '" + e.getArgs().get("email") + "' is invalid.";
            case UserErrors.EMPTY_PASSWORD -> "password cannot be empty.";
            default -> e.getMessage();
        };
        return "Row " + row + ": " + reason;
    }

    private static Optional<String> getCsvValue(Map<String, Integer> headerMap, String[] line, String key) {
        if (!headerMap.containsKey(key)) {
            return Optional.empty();
        }
        return Optional.of(line[headerMap.get(key)].trim());
    }
}
