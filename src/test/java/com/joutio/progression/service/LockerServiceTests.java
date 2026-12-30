package com.joutio.progression.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import com.joutio.TestcontainersConfiguration;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.valueobject.Email;
import com.joutio.identity.valueobject.PremiumSource;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.aggregate.Locker;
import com.joutio.progression.aggregate.TopicProgress;
import com.joutio.progression.repository.TopicProgresses;
import com.joutio.progression.valueobject.Avatar;
import com.joutio.progression.valueobject.AvatarStyle;
import com.joutio.progression.valueobject.WornTitle;
import com.joutio.shared.exception.Problem;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.TitleTier;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.ApplicationModuleTest.BootstrapMode;

@ApplicationModuleTest(mode = BootstrapMode.ALL_DEPENDENCIES)
@Import(TestcontainersConfiguration.class)
class LockerServiceTests {

    static final Avatar LORELEI = new Avatar(AvatarStyle.LORELEI, Map.of("hair", "full"));

    @Autowired LockerService lockers;
    @Autowired AccountService accounts;
    @Autowired TopicProgresses progresses;
    @Autowired JdbcClient jdbc;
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
        lockers.takeOffAvatar(ada);
        lockers.takeOffTitle(ada);
        assertThat(lockers.find(ada)).isEmpty();

        lockers.wearAvatar(ada, new Avatar(AvatarStyle.BASE, Map.of("hair", "full")));
        Locker locker = lockers.find(ada).orElseThrow();
        assertThat(locker.avatar()).contains(new Avatar(AvatarStyle.BASE, Map.of("hair", "full")));

        lockers.wearAvatar(ada, new Avatar(AvatarStyle.BASE, Map.of("hair", "full")));
        assertThat(lockers.find(ada).orElseThrow().getVersion()).isEqualTo(locker.getVersion());

        lockers.wearAvatar(ada, new Avatar(AvatarStyle.BASE, Map.of("hair", "short")));
        assertThat(lockers.find(ada).orElseThrow().avatar().orElseThrow().traits()).containsExactly(Map.entry("hair", "short"));
        assertThat(lockers.find(ada).orElseThrow().getVersion()).isGreaterThan(locker.getVersion());
    }

    @Test
    void aTitleIsEarnedInItsOwnTopic() {
        TopicIdentifier topic = new TopicIdentifier(UUID.randomUUID());
        TopicProgress progress = new TopicProgress(ada, topic);
        progress.gain(600, Instant.parse("2026-12-01T12:00:00Z"));
        progresses.save(progress);

        lockers.wearTitle(ada, new WornTitle(topic, TitleTier.BRONZE));
        assertThat(lockers.find(ada).orElseThrow().title()).contains(new WornTitle(topic, TitleTier.BRONZE));
        assertThatThrownBy(() -> lockers.wearTitle(ada, new WornTitle(topic, TitleTier.OR))).isInstanceOf(Problem.class);
        assertThatThrownBy(() -> lockers.wearTitle(ada, new WornTitle(new TopicIdentifier(UUID.randomUUID()), TitleTier.FER))).isInstanceOf(Problem.class);
        lockers.takeOffTitle(ada);
        assertThat(lockers.find(ada).orElseThrow().title()).isEmpty();
    }

    @Test
    void losingPremiumKeepsTheWornAvatar() {
        accounts.grantPremium(account, PremiumSource.MANUAL, null, AccountIdentifier.SYSTEM);
        lockers.wearAvatar(ada, LORELEI);
        accounts.revokePremium(account, null, AccountIdentifier.SYSTEM);

        lockers.wearAvatar(ada, LORELEI);
        assertThat(lockers.find(ada).orElseThrow().avatar()).contains(LORELEI);
        assertThatThrownBy(() -> lockers.wearAvatar(ada, new Avatar(AvatarStyle.NOTIONISTS, Map.of()))).isInstanceOf(Problem.class);
        lockers.takeOffAvatar(ada);
        assertThatThrownBy(() -> lockers.wearAvatar(ada, LORELEI)).isInstanceOf(Problem.class);
    }

    @Test
    void aDeletedAccountHasNoLocker() {
        lockers.wearAvatar(ada, new Avatar(AvatarStyle.BASE, Map.of("hair", "full")));
        accounts.delete(account);
        await().until(() -> lockers.find(ada).isEmpty());
        assertThat(rows("select count(*) from locker where player = ?")).isZero();
        assertThat(rows("select count(*) from locker_traits t join locker l on l.id = t.locker where l.player = ?")).isZero();
    }
}
