package judgels.user;

import com.google.common.collect.Lists;
import jakarta.annotation.Nullable;
import jakarta.inject.Inject;
import jakarta.ws.rs.BadRequestException;
import java.security.NoSuchAlgorithmException;
import java.security.spec.InvalidKeySpecException;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import judgels.api.user.User;
import judgels.api.user.UserData;
import judgels.api.user.UserUpdateData;
import judgels.persistence.api.OrderDir;
import judgels.persistence.api.Page;
import judgels.persistence.dao.AccountRegistrationEmailDao;
import judgels.persistence.dao.UserDao;
import judgels.persistence.dao.UserDao.UserQueryBuilder;
import judgels.persistence.model.UserModel;
import judgels.persistence.model.UserModel_;

public class UserStore {
    // Keep in sync with the Username validation of the registration form in judgels-client.
    private static final Pattern USERNAME_PATTERN = Pattern.compile("[a-zA-Z0-9._]{3,20}");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("[^\\s@]+@[^\\s@]+");
    private static final int MAX_EMAIL_LENGTH = 100;

    private final UserDao userDao;
    private final AccountRegistrationEmailDao accountRegistrationEmailDao;

    @Inject
    public UserStore(UserDao userDao, AccountRegistrationEmailDao accountRegistrationEmailDao) {
        this.userDao = userDao;
        this.accountRegistrationEmailDao = accountRegistrationEmailDao;
    }

    public User createUser(UserData userData) {
        checkNewUser(userData);

        UserModel model = new UserModel();
        toModel(userData, model);
        return fromModel(userDao.insert(model));
    }

    public User createUserWithJid(String jid, UserData userData) {
        checkNewUser(userData);

        UserModel model = new UserModel();
        toModel(userData, model);
        return fromModel(userDao.insertWithJid(jid, model));
    }

    public Optional<User> getUserById(int userId) {
        return userDao.selectById(userId).map(UserStore::fromModel);
    }

    public Optional<User> getUserByJid(String userJid) {
        return userDao.selectByJid(userJid).map(UserStore::fromModel);
    }

    public Optional<String> getUserEmailByJid(String userJid) {
        return userDao.selectByJid(userJid).map(model -> model.email);
    }

    public Map<String, User> getUsersByJids(Collection<String> userJids) {
        Map<String, UserModel> userModels = userDao.selectByJids(userJids);
        return userModels.values().stream().map(UserStore::fromModel).collect(Collectors.toMap(User::getJid, p -> p));
    }

    public Optional<User> getUserByUsername(String username) {
        return userDao.selectByUsername(username).map(UserStore::fromModel);
    }

    public Map<String, User> getUsersByUsername(Collection<String> usernames) {
        return userDao.selectAllByUsernames(usernames).stream()
                .collect(Collectors.toMap(m -> m.username, UserStore::fromModel));
    }

    public Optional<User> getUserByUsernameAndPassword(String username, String password) {
        return userDao.selectByUsername(username)
                .filter(model -> validatePassword(password, model.password))
                .map(UserStore::fromModel);
    }

    public Optional<User> getUserByEmailAndPassword(String email, String password) {
        return userDao.selectByEmail(email)
                .filter(model -> validatePassword(password, model.password))
                .map(UserStore::fromModel);
    }

    public Optional<User> getUserByEmail(String email) {
        return userDao.selectByEmail(email).map(UserStore::fromModel);
    }

    // A user who registered must activate their account by email before logging in.
    // A user created any other way, e.g. by an admin, has nothing to activate.
    public boolean isUserActivated(String userJid) {
        return accountRegistrationEmailDao.selectByUserJid(userJid)
                .map(model -> model.verified)
                .orElse(true);
    }

    public Page<User> getUsers(
            Optional<String> termFilter,
            int pageNumber,
            int pageSize,
            Optional<String> orderBy,
            Optional<OrderDir> orderDir) {

        UserQueryBuilder query = userDao.select();

        if (termFilter.isPresent()) {
            query.whereTermsMatch(termFilter.get());
        }

        return query
                .orderBy(orderBy.orElse(UserModel_.USERNAME), orderDir.orElse(OrderDir.ASC))
                .paged(pageNumber, pageSize)
                .mapPage(p -> Lists.transform(p, UserStore::fromModel));
    }

    public User updateUser(String userJid, UserUpdateData data) {
        UserModel model = userDao.findByJid(userJid);

        // An unchanged username or email is not checked, because older users may have one that is not valid.
        if (data.getUsername().isPresent() && !data.getUsername().get().equals(model.username)) {
            checkUsernameValid(data.getUsername().get());
            checkUsernameAvailable(data.getUsername().get(), Optional.of(userJid));
        }
        if (data.getEmail().isPresent() && !data.getEmail().get().equals(model.email)) {
            checkEmailValid(data.getEmail().get());
            checkEmailAvailable(data.getEmail().get(), Optional.of(userJid));
        }
        checkPasswordValid(data.getPassword());

        toModel(data, model);
        return fromModel(userDao.updateByJid(userJid, model));
    }

    public void updateUserPassword(String userJid, String newPassword) {
        updateUser(userJid, new UserUpdateData.Builder()
                .password(newPassword)
                .build());
    }

    public Optional<String> getUserAvatarFilename(String userJid) {
        return userDao.selectByJid(userJid).flatMap(model ->
                Optional.ofNullable(model.avatarFilename));
    }

    public void updateUserAvatar(String userJid, @Nullable String newAvatarFilename) {
        UserModel model = userDao.findByJid(userJid);
        model.avatarFilename = newAvatarFilename;
        userDao.update(model);
    }

    public Optional<String> translateUsernameToJid(String username) {
        return userDao.selectByUsername(username).map(m -> m.jid);
    }

    public Map<String, String> translateUsernamesToJids(Collection<String> usernames) {
        return userDao.selectAllByUsernames(usernames).stream()
                .collect(Collectors.toMap(m -> m.username, m -> m.jid));
    }

    private void checkNewUser(UserData data) {
        checkUsernameValid(data.getUsername());
        checkUsernameAvailable(data.getUsername(), Optional.empty());
        checkEmailValid(data.getEmail());
        checkEmailAvailable(data.getEmail(), Optional.empty());
        checkPasswordValid(data.getPassword());
    }

    // A user without a password is fine, e.g. one who registered with Google. They can't log in with a password.
    private static void checkPasswordValid(Optional<String> password) {
        if (password.isPresent() && password.get().isEmpty()) {
            throw new BadRequestException("The password cannot be empty.");
        }
    }

    private static void checkUsernameValid(String username) {
        if (!USERNAME_PATTERN.matcher(username).matches()) {
            throw new BadRequestException("Invalid username: '" + username + "'. "
                    + "It must contain between 3 and 20 alphanumeric characters, dots, or underscores.");
        }
    }

    private void checkUsernameAvailable(String username, Optional<String> ownerJid) {
        Optional<String> existingJid = userDao.selectByUsername(username).map(m -> m.jid);
        if (existingJid.isPresent() && !existingJid.equals(ownerJid)) {
            throw new BadRequestException("Username '" + username + "' already exists.");
        }
    }

    private static void checkEmailValid(String email) {
        if (!EMAIL_PATTERN.matcher(email).matches() || email.length() > MAX_EMAIL_LENGTH) {
            throw new BadRequestException("Invalid email: '" + email + "'. "
                    + "It must be an email address of at most " + MAX_EMAIL_LENGTH + " characters.");
        }
    }

    private void checkEmailAvailable(String email, Optional<String> ownerJid) {
        Optional<String> existingJid = userDao.selectByEmail(email).map(m -> m.jid);
        if (existingJid.isPresent() && !existingJid.equals(ownerJid)) {
            throw new BadRequestException("Email '" + email + "' already exists.");
        }
    }

    private static User fromModel(UserModel model) {
        return new User.Builder()
                .id((int) model.id)
                .jid(model.jid)
                .username(model.username)
                .email(model.email)
                .build();
    }

    private static void toModel(UserData data, UserModel model) {
        model.username = data.getUsername();
        model.email = data.getEmail();
        setPassword(model, data.getPassword());
    }

    private static void toModel(UserUpdateData data, UserModel model) {
        data.getUsername().ifPresent(username -> model.username = username);
        data.getEmail().ifPresent(email -> model.email = email);
        data.getPassword().ifPresent(password -> setPassword(model, data.getPassword()));
    }

    private static void setPassword(UserModel model, Optional<String> password) {
        if (password.isPresent()) {
            model.password = hashPassword(password.get());
        } else {
            model.password = "";
        }
    }

    private static String hashPassword(String password) {
        try {
            return PasswordHash.createHash(password);
        } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
            throw new IllegalStateException(e);
        }
    }

    private static boolean validatePassword(String password, String correctPassword) {
        try {
            return PasswordHash.validatePassword(password, correctPassword);
        } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
            throw new IllegalStateException(e);
        }
    }
}
