package judgels.user;

import static java.util.stream.Collectors.toMap;

import jakarta.inject.Inject;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import judgels.api.profile.Profile;
import judgels.api.user.UsersAddResponse;
import judgels.api.user.UsersRemoveResponse;
import judgels.profile.ProfileStore;

/** Adds or removes the users that exist among the given usernames, and reports what happened to each username. */
public class UserBatchEditor {
    private final UserStore userStore;
    private final ProfileStore profileStore;

    @Inject
    public UserBatchEditor(UserStore userStore, ProfileStore profileStore) {
        this.userStore = userStore;
        this.profileStore = profileStore;
    }

    /** {@code adder} takes a user JID, and returns false if the user was already added. */
    public UsersAddResponse addUsers(Set<String> usernames, Predicate<String> adder) {
        Map<String, String> usernameToJidMap = userStore.translateUsernamesToJids(usernames);

        Set<String> addedUsernames = new TreeSet<>();
        Set<String> alreadyAddedUsernames = new TreeSet<>();
        usernameToJidMap.forEach((username, userJid) ->
                (adder.test(userJid) ? addedUsernames : alreadyAddedUsernames).add(username));

        Map<String, Profile> profilesMap = profileStore.getProfiles(usernameToJidMap.values());
        return new UsersAddResponse.Builder()
                .addedProfilesMap(getProfilesByUsername(addedUsernames, usernameToJidMap, profilesMap))
                .alreadyAddedProfilesMap(getProfilesByUsername(alreadyAddedUsernames, usernameToJidMap, profilesMap))
                .unknownUsernames(getUnknownUsernames(usernames, usernameToJidMap.keySet()))
                .build();
    }

    /** {@code remover} takes a user JID, and returns false if the user was not a member. */
    public UsersRemoveResponse removeUsers(Set<String> usernames, Predicate<String> remover) {
        Map<String, String> usernameToJidMap = userStore.translateUsernamesToJids(usernames);

        Set<String> removedUsernames = new TreeSet<>();
        Set<String> notMemberUsernames = new TreeSet<>();
        usernameToJidMap.forEach((username, userJid) ->
                (remover.test(userJid) ? removedUsernames : notMemberUsernames).add(username));

        Map<String, Profile> profilesMap = profileStore.getProfiles(usernameToJidMap.values());
        return new UsersRemoveResponse.Builder()
                .removedProfilesMap(getProfilesByUsername(removedUsernames, usernameToJidMap, profilesMap))
                .notMemberUsernames(notMemberUsernames)
                .unknownUsernames(getUnknownUsernames(usernames, usernameToJidMap.keySet()))
                .build();
    }

    private static Map<String, Profile> getProfilesByUsername(
            Set<String> usernames,
            Map<String, String> usernameToJidMap,
            Map<String, Profile> profilesMap) {

        return usernames.stream().collect(toMap(u -> u, u -> profilesMap.get(usernameToJidMap.get(u))));
    }

    // The database may match usernames case-insensitively, so a found username can differ in case from the given one.
    private static Set<String> getUnknownUsernames(Set<String> usernames, Collection<String> foundUsernames) {
        Set<String> found = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        found.addAll(foundUsernames);

        Set<String> unknown = new TreeSet<>(usernames);
        unknown.removeIf(found::contains);
        return unknown;
    }
}
