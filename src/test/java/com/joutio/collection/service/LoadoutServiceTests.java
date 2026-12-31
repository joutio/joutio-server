package com.joutio.collection.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import com.joutio.TestcontainersConfiguration;
import com.joutio.collection.aggregate.Loadout;
import com.joutio.collection.valueobject.Avatar;
import com.joutio.collection.valueobject.AvatarStyle;
import com.joutio.collection.valueobject.WornTitle;
import com.joutio.identity.event.AccountEvent.AccountPremiumExpired;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.valueobject.Email;
import com.joutio.identity.valueobject.PremiumSource;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.aggregate.TopicMastery;
import com.joutio.progression.repository.TopicMasteries;
import com.joutio.shared.problem.Problem;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.TitleTier;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.ApplicationModuleTest.BootstrapMode;
import org.springframework.transaction.support.TransactionTemplate;

@ApplicationModuleTest(mode = BootstrapMode.ALL_DEPENDENCIES)
@Import(TestcontainersConfiguration.class)
class LoadoutServiceTests {

    static final Avatar LORELEI = new Avatar(AvatarStyle.LORELEI, Map.of("hair", "full"));

    @Autowired LoadoutService loadouts;
    @Autowired AccountService accounts;
    @Autowired TopicMasteries masteries;
    @Autowired JdbcClient jdbc;
    @Autowired ApplicationEventPublisher publisher;
    @Autowired TransactionTemplate transactions;
    PlayerIdentifier ada;
    AccountIdentifier account;

    @BeforeEach
    void player() {
        account = new AccountIdentifier(UUID.randomUUID());
        accounts.register(account, new Email(account.id() + "@joutio.test"), null);
        ada = new PlayerIdentifier(account.id());
    }

    int rows(String sql) {
        return jdbc.sql(sql).param(ada.id()).query(Integer.class).single();
    }

    @Test
    void theLockerIsCreatedAtTheFirstChange() {
        loadouts.takeOffAvatar(ada);
        loadouts.takeOffTitle(ada);
        assertThat(loadouts.find(ada)).isEmpty();

        loadouts.wearAvatar(ada, new Avatar(AvatarStyle.BASE, Map.of("hair", "full")));
        Loadout loadout = loadouts.find(ada).orElseThrow();
        assertThat(loadout.avatar()).contains(new Avatar(AvatarStyle.BASE, Map.of("hair", "full")));

        loadouts.wearAvatar(ada, new Avatar(AvatarStyle.BASE, Map.of("hair", "full")));
        assertThat(loadouts.find(ada).orElseThrow().getVersion()).isEqualTo(loadout.getVersion());

        loadouts.wearAvatar(ada, new Avatar(AvatarStyle.BASE, Map.of("hair", "short")));
        assertThat(loadouts.find(ada).orElseThrow().avatar().orElseThrow().traits()).containsExactly(Map.entry("hair", "short"));
        assertThat(loadouts.find(ada).orElseThrow().getVersion()).isGreaterThan(loadout.getVersion());
    }

    @Test
    void aTitleIsEarnedInItsOwnTopic() {
        TopicIdentifier topic = new TopicIdentifier(UUID.randomUUID());
        TopicMastery progress = new TopicMastery(ada, topic);
        progress.gain(600, Instant.parse("2026-12-01T12:00:00Z"));
        masteries.save(progress);

        loadouts.wearTitle(ada, new WornTitle(topic, TitleTier.BRONZE));
        assertThat(loadouts.find(ada).orElseThrow().title()).contains(new WornTitle(topic, TitleTier.BRONZE));
        assertThatThrownBy(() -> loadouts.wearTitle(ada, new WornTitle(topic, TitleTier.OR))).isInstanceOf(Problem.class);
        assertThatThrownBy(() -> loadouts.wearTitle(ada, new WornTitle(new TopicIdentifier(UUID.randomUUID()), TitleTier.FER))).isInstanceOf(Problem.class);
        loadouts.takeOffTitle(ada);
        assertThat(loadouts.find(ada).orElseThrow().title()).isEmpty();
    }

    @Test
    void losingPremiumTakesOffTheLentAvatar() {
        accounts.grantPremium(account, PremiumSource.MANUAL, null, AccountIdentifier.SYSTEM);
        loadouts.wearAvatar(ada, LORELEI);
        accounts.revokePremium(account, null, AccountIdentifier.SYSTEM);

        await().untilAsserted(() -> assertThat(loadouts.find(ada).orElseThrow().avatar()).isEmpty());
        assertThatThrownBy(() -> loadouts.wearAvatar(ada, LORELEI)).isInstanceOf(Problem.class);
    }

    @Test
    void anExpiredPremiumTakesOffTheLentAvatar() {
        accounts.grantPremium(account, PremiumSource.MANUAL, null, AccountIdentifier.SYSTEM);
        loadouts.wearAvatar(ada, LORELEI);
        jdbc.sql("update premium set until = now() - interval '1 minute' where account_id = ?").param(account.id()).update();
        transactions.executeWithoutResult(status -> publisher.publishEvent(new AccountPremiumExpired(account)));

        await().untilAsserted(() -> assertThat(loadouts.find(ada).orElseThrow().avatar()).isEmpty());
    }

    @Test
    void aDeletedAccountHasNoLoadout() {
        loadouts.wearAvatar(ada, new Avatar(AvatarStyle.BASE, Map.of("hair", "full")));
        accounts.delete(account);
        await().until(() -> loadouts.find(ada).isEmpty());
        assertThat(rows("select count(*) from loadout where player = ?")).isZero();
        assertThat(rows("select count(*) from loadout_traits t join loadout l on l.id = t.loadout_id where l.player = ?")).isZero();
    }
}
