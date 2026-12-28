package judgels.session;

import static judgels.session.Actors.GUEST;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;
import static org.mockito.MockitoAnnotations.initMocks;

import jakarta.ws.rs.NotAuthorizedException;
import java.util.Optional;
import judgels.api.session.Session;
import judgels.core.PerRequestActorProvider;
import judgels.core.api.AuthHeader;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;

class ActorCheckerTests {
    private static final String BEARER_TOKEN = "token";
    private static final AuthHeader AUTH_HEADER = AuthHeader.of(BEARER_TOKEN);
    private static final String ACTOR_JID = "JIDUSERactor";

    @Mock private SessionStore sessionStore;
    private ActorChecker actorChecker;

    @BeforeEach
    void before() {
        initMocks(this);
        actorChecker = new ActorChecker(sessionStore);
    }

    @AfterEach
    void after() {
        PerRequestActorProvider.clearJid();
    }

    @Nested
    class Check {
        @Nested
        class WhenAuthHeaderIsValid {
            private String actorJid;

            @BeforeEach
            void before() {
                when(sessionStore.getSessionByToken(BEARER_TOKEN)).thenReturn(Optional.of(Session.of(BEARER_TOKEN, ACTOR_JID)));
                actorJid = actorChecker.check(AUTH_HEADER);
            }

            @Test
            void returns_actor_jid() {
                assertThat(actorJid).isEqualTo(ACTOR_JID);
            }

            @Test
            void sets_actor_jid() {
                assertThat(PerRequestActorProvider.getJid()).contains(ACTOR_JID);
            }
        }

        @Nested
        class WhenAuthHeaderIsMissing {
            @Test
            void throws_unauthorized() {
                assertThatThrownBy(() -> actorChecker.check((AuthHeader) null))
                        .isInstanceOf(NotAuthorizedException.class);
            }
        }

        @Nested
        class WhenAuthHeaderIsInvalid {
            @BeforeEach
            void before() {
                when(sessionStore.getSessionByToken(BEARER_TOKEN)).thenReturn(Optional.empty());
            }

            @Test
            void throws_unauthorized() {
                assertThatThrownBy(() -> actorChecker.check(AUTH_HEADER))
                        .isInstanceOf(NotAuthorizedException.class);
            }
        }

        @Nested
        class WhenAuthHeaderIsOptionalAndEmpty {
            @Test
            void returns_guest() {
                assertThat(actorChecker.check(Optional.empty())).isEqualTo(GUEST);
            }
        }
    }
}
