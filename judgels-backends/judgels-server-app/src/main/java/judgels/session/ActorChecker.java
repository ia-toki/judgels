package judgels.session;

import static judgels.session.Actors.GUEST;

import jakarta.annotation.Nullable;
import jakarta.inject.Inject;
import jakarta.ws.rs.NotAuthorizedException;
import java.util.Optional;
import judgels.api.session.Session;
import judgels.core.PerRequestActorProvider;
import judgels.core.api.AuthHeader;

public class ActorChecker {
    private final SessionStore sessionStore;

    @Inject
    public ActorChecker(SessionStore sessionStore) {
        this.sessionStore = sessionStore;
    }

    public String check(Optional<AuthHeader> authHeader) {
        PerRequestActorProvider.clearJid();

        if (!authHeader.isPresent()) {
            return GUEST;
        }
        return check(authHeader.get());
    }

    public String check(@Nullable AuthHeader authHeader) {
        PerRequestActorProvider.clearJid();

        if (authHeader == null) {
            throw new NotAuthorizedException("You are not logged in.", "Bearer");
        }

        Session session = sessionStore.getSessionByToken(authHeader.getBearerToken())
                .orElseThrow(() -> new NotAuthorizedException("You are not logged in.", "Bearer"));

        String actorJid = session.getUserJid();

        PerRequestActorProvider.setJid(actorJid);

        return actorJid;
    }
}
