package com.joutio.progression.aggregate;

import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.entity.TopicMonth;
import com.joutio.progression.identifier.TopicProgressIdentifier;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.TitleTier;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.EnumType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.MapKeyEnumerated;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Association;
import org.springframework.data.domain.AbstractAggregateRoot;

/** L'XP d'un joueur sur un sujet, en tout et par mois (UTC), et les paliers qu'elle lui a ouverts. */
@Getter
public class TopicProgress extends AbstractAggregateRoot<TopicProgress> implements AggregateRoot<TopicProgress, TopicProgressIdentifier> {

    private final TopicProgressIdentifier id;
    private final Association<Player, PlayerIdentifier> player;
    private final Association<Topic, TopicIdentifier> topic;
    private int xp;
    private int games;
    private final @JoinColumn(name = "topic_progress_id", nullable = false) @OrderBy("month") List<TopicMonth> months = new ArrayList<>();
    private final @ElementCollection @MapKeyEnumerated(EnumType.STRING) @MapKeyColumn(name = "tier") @Column(name = "unlocked_at") Map<TitleTier, Instant> titles = new EnumMap<>(TitleTier.class);
    private @Version Long version;

    public TopicProgress(PlayerIdentifier player, TopicIdentifier topic) {
        this.id = new TopicProgressIdentifier(UUID.randomUUID());
        this.player = Association.forId(player);
        this.topic = Association.forId(topic);
    }

    /** Ajoute l'XP d'un duel et rend les paliers qu'il ouvre ; le fer s'ouvre au premier duel, même sans point. */
    public Set<TitleTier> gain(int gained, Instant now) {
        xp += gained;
        games++;
        month(now.atOffset(ZoneOffset.UTC).toLocalDate().withDayOfMonth(1)).gain(gained);
        Set<TitleTier> opened = EnumSet.noneOf(TitleTier.class);
        for (TitleTier tier : TitleTier.values()) {
            if (xp >= tier.getXp() && titles.putIfAbsent(tier, now) == null) {
                opened.add(tier);
            }
        }
        return opened;
    }

    /** L'XP du mois qui commence ce jour-là, zéro s'il n'a pas été joué. */
    public int xpIn(LocalDate month) {
        return months.stream().filter(it -> it.getMonth().equals(month)).mapToInt(TopicMonth::getXp).findFirst().orElse(0);
    }

    private TopicMonth month(LocalDate month) {
        return months.stream().filter(it -> it.getMonth().equals(month)).findFirst().orElseGet(() -> {
            TopicMonth opened = new TopicMonth(player, topic, month);
            months.add(opened);
            return opened;
        });
    }
}
