package judgels.core;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PerRequestActorProviderTests {
    @BeforeEach
    @AfterEach
    void clear() {
        PerRequestActorProvider.clearJid();
        PerRequestActorProvider.clearIpAddress();
    }

    @Test
    void sets_and_gets_jid() {
        assertThat(PerRequestActorProvider.getJid()).isEmpty();
        PerRequestActorProvider.setJid("jid");
        assertThat(PerRequestActorProvider.getJid()).contains("jid");
    }

    @Test
    void sets_and_gets_ip_address() {
        assertThat(PerRequestActorProvider.getIpAddress()).isEmpty();
        PerRequestActorProvider.setIpAddress("ip");
        assertThat(PerRequestActorProvider.getIpAddress()).contains("ip");
    }
}
