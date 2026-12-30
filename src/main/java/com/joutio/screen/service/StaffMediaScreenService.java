package com.joutio.screen.service;

import com.joutio.game.service.GameImageTraceService;
import com.joutio.media.service.MediaInventoryService;
import com.joutio.media.valueobject.AdminMediaObject;
import com.joutio.media.valueobject.AdminMediaUsage;
import com.joutio.media.valueobject.AdminMediaUsagePage;
import com.joutio.media.valueobject.MediaInventory;
import com.joutio.media.valueobject.MediaOrigin;
import com.joutio.moderation.service.BugScreenshotTraceService;
import com.joutio.moderation.service.QuestionReportImageTraceService;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.screen.view.PlayerCard;
import com.joutio.screen.view.StaffMediaItem;
import com.joutio.screen.view.StaffMediaPlace;
import com.joutio.screen.view.StaffMediaScreen;
import com.joutio.screen.view.StaffMediaSort;
import com.joutio.screen.view.StaffMediaTrace;
import com.joutio.screen.view.StaffMediaUploader;
import com.joutio.screen.view.StaffMediaUsage;
import com.joutio.screen.view.StaffMediaUse;
import com.joutio.screen.view.TopicItem;
import com.joutio.shared.valueobject.Language;
import com.joutio.shared.valueobject.SearchResponse;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.service.TopicImageUsageService;
import com.joutio.topic.valueobject.TopicImage;
import com.joutio.topic.valueobject.TopicImageRole;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;

/**
 * Modération › Médias : les images stockées, où elles servent et qui les a envoyées. Trier et compter demandent de lire tout le
 * stockage avant de paginer.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class StaffMediaScreenService {

    /** Une requête n'accepte qu'un nombre borné de paramètres. */
    private static final int BATCH = 1000;

    private final MediaInventoryService inventory;
    private final PlayerService players;
    private final TopicImageUsageService topicImages;
    private final GameImageTraceService playedImages;
    private final QuestionReportImageTraceService reportedImages;
    private final BugScreenshotTraceService bugScreenshots;
    private final PlayerCardService cards;
    private final TopicItemService topicItems;

    /**
     * Les utilisations demandées s'ajoutent entre elles, « non utilisée » comprise : affichée nulle part, et gardée par rien. Le reste
     * se cumule. La recherche lit la clé, le
     * pseudonyme des envoyeurs, et celui du joueur ou le nom du sujet qui affiche l'image.
     */
    public StaffMediaScreen media(PlayerIdentifier me, @Nullable String text, @Nullable MediaOrigin origin, Set<StaffMediaUse> uses,
                                  boolean unused, StaffMediaSort sort, int page, int size) {
        Language language = language(me);
        MediaInventory stored = inventory.inventory();
        String needle = text == null ? "" : text.strip().toLowerCase(Locale.ROOT);
        List<AdminMediaObject> among = stored.objects().stream().filter(object -> origin == null || originOf(object) == origin).toList();
        List<AdminMediaObject> kept = uses.isEmpty() && !unused ? among : used(among, uses, unused);
        List<AdminMediaObject> found = (needle.isEmpty() ? kept : matching(kept, needle, language)).stream().sorted(order(sort)).toList();
        Pageable requested = PageRequest.of(page, size);
        Page<AdminMediaObject> result = new PageImpl<>(found.stream().skip(requested.getOffset()).limit(size).toList(), requested, found.size());
        Map<String, StaffMediaItem> items = items(result.getContent(), language);
        return new StaffMediaScreen(SearchResponse.of(result, object -> items.get(object.key())), stored.truncated());
    }

    public StaffMediaItem object(PlayerIdentifier me, String key) {
        return items(List.of(inventory.object(key)), language(me)).get(key);
    }

    /** Les joueurs qui ont envoyé des images, du plus gros volume au plus petit. */
    public SearchResponse<StaffMediaUsage> usage(int page, int size) {
        AdminMediaUsagePage usage = inventory.usage(page, size);
        Map<PlayerIdentifier, PlayerCard> profiles = cards.of(usage.content().stream().map(StaffMediaScreenService::uploader).collect(Collectors.toSet()));
        Page<AdminMediaUsage> result = new PageImpl<>(usage.content(), PageRequest.of(page, size), usage.totalElements());
        return SearchResponse.of(result, it -> new StaffMediaUsage(uploader(it), profiles.get(uploader(it)), it.assetCount(), it.bytes()));
    }

    private static PlayerIdentifier uploader(AdminMediaUsage usage) {
        return new PlayerIdentifier(usage.uploadedBy().id());
    }

    private Language language(PlayerIdentifier me) {
        return players.find(me).map(Player::getLanguage).orElse(Language.FR);
    }

    private List<AdminMediaObject> used(List<AdminMediaObject> objects, Set<StaffMediaUse> uses, boolean unused) {
        Map<String, List<Shown>> shown = shown(objects);
        Map<String, List<StaffMediaTrace>> traces = unused ? traces(objects.stream().filter(object -> !shown.containsKey(object.url())).toList()) : Map.of();
        return objects.stream().filter(object -> {
            List<Shown> places = shown.getOrDefault(object.url(), List.of());
            return places.isEmpty() ? unused && !traces.containsKey(object.url()) : places.stream().anyMatch(place -> uses.contains(place.use()));
        }).toList();
    }

    private List<AdminMediaObject> matching(List<AdminMediaObject> objects, String needle, Language language) {
        Map<String, List<Shown>> shown = shown(objects);
        Map<PlayerIdentifier, Player> profiles = players.byId(playersOf(objects, shown));
        Map<TopicIdentifier, TopicItem> topics = topicItems.byId(topicsOf(shown), language);
        return objects.stream().filter(object -> {
            List<Shown> places = shown.getOrDefault(object.url(), List.of());
            Stream<String> pseudonyms = Stream.concat(uploaders(object), places.stream().map(Shown::player))
                    .filter(profiles::containsKey)
                    .map(id -> profiles.get(id).getPseudonym().pseudonym());
            Stream<String> names = places.stream().map(Shown::topic).filter(topics::containsKey).map(id -> topics.get(id).name());
            return Stream.of(Stream.of(object.key()), pseudonyms, names).flatMap(it -> it)
                    .anyMatch(it -> it.toLowerCase(Locale.ROOT).contains(needle));
        }).toList();
    }

    private Map<String, StaffMediaItem> items(List<AdminMediaObject> objects, Language language) {
        Map<String, List<Shown>> shown = shown(objects);
        Map<PlayerIdentifier, PlayerCard> profiles = cards.of(playersOf(objects, shown));
        Map<TopicIdentifier, TopicItem> topics = topicItems.byId(topicsOf(shown), language);
        Map<String, List<StaffMediaTrace>> traces = traces(objects);
        return objects.stream().collect(Collectors.toMap(AdminMediaObject::key, object -> new StaffMediaItem(
                object.key(), originOf(object), object.url(), object.sizeBytes(), object.lastModified(),
                shown.getOrDefault(object.url(), List.of()).stream()
                        .map(it -> new StaffMediaPlace(it.use(), it.player() == null ? null : profiles.get(it.player()),
                                it.topic() == null ? null : topics.get(it.topic())))
                        .toList(),
                traces.getOrDefault(object.url(), List.of()),
                uploaders(object).map(id -> new StaffMediaUploader(id, profiles.get(id))).toList())));
    }

    /** Un affichage : chez un joueur, ou dans un sujet. */
    private record Shown(String url, StaffMediaUse use, @Nullable PlayerIdentifier player, @Nullable TopicIdentifier topic) {

        static Shown of(Player player) {
            return new Shown(player.getBanner().bannerUrl(), StaffMediaUse.PROFILE_BANNER, player.getId(), null);
        }

        static Shown of(TopicImage image) {
            return new Shown(image.url(), useOf(image.role()), null, image.topic());
        }

        private static StaffMediaUse useOf(TopicImageRole role) {
            return switch (role) {
                case BANNER -> StaffMediaUse.TOPIC_BANNER;
                case PICTOGRAM -> StaffMediaUse.PICTOGRAM;
                case QUESTION -> StaffMediaUse.QUESTION;
            };
        }
    }

    /** Les affichages de chaque adresse ; une adresse affichée nulle part est absente. */
    private Map<String, List<Shown>> shown(List<AdminMediaObject> objects) {
        return batches(objects)
                .flatMap(batch -> Stream.concat(players.withBannerAmong(batch).stream().map(Shown::of), topicImages.among(batch).stream().map(Shown::of)))
                .collect(Collectors.groupingBy(Shown::url));
    }

    /** Ce qui garde chaque adresse ; une adresse que rien ne garde est absente. */
    private Map<String, List<StaffMediaTrace>> traces(List<AdminMediaObject> objects) {
        record Kept(String url, StaffMediaTrace by) {}
        return batches(objects)
                .flatMap(batch -> Stream.concat(playedImages.kept(batch).stream().map(url -> new Kept(url, StaffMediaTrace.GAME)),
                        Stream.concat(reportedImages.kept(batch).stream(), bugScreenshots.kept(batch).stream()).distinct().map(url -> new Kept(url, StaffMediaTrace.REPORT))))
                .collect(Collectors.groupingBy(Kept::url, Collectors.mapping(Kept::by, Collectors.toList())));
    }

    private static Stream<List<String>> batches(List<AdminMediaObject> objects) {
        List<String> urls = objects.stream().map(AdminMediaObject::url).toList();
        return IntStream.iterate(0, start -> start < urls.size(), start -> start + BATCH)
                .mapToObj(start -> urls.subList(start, Math.min(start + BATCH, urls.size())));
    }

    private static Set<PlayerIdentifier> playersOf(List<AdminMediaObject> objects, Map<String, List<Shown>> shown) {
        return Stream.concat(objects.stream().flatMap(StaffMediaScreenService::uploaders), all(shown).map(Shown::player).filter(it -> it != null))
                .collect(Collectors.toSet());
    }

    private static Set<TopicIdentifier> topicsOf(Map<String, List<Shown>> shown) {
        return all(shown).map(Shown::topic).filter(it -> it != null).collect(Collectors.toSet());
    }

    private static Stream<Shown> all(Map<String, List<Shown>> shown) {
        return shown.values().stream().flatMap(Collection::stream);
    }

    private static Stream<PlayerIdentifier> uploaders(AdminMediaObject object) {
        return object.uploaders().stream().map(account -> new PlayerIdentifier(account.id()));
    }

    /** Les pictogrammes de départ comptent comme des images de départ. */
    private static @Nullable MediaOrigin originOf(AdminMediaObject object) {
        if (MediaOrigin.UPLOAD.holds(object.key())) {
            return MediaOrigin.UPLOAD;
        }
        return MediaOrigin.holdsSeed(object.key()) ? MediaOrigin.SEED : null;
    }

    private static Comparator<AdminMediaObject> order(StaffMediaSort sort) {
        Comparator<AdminMediaObject> order = switch (sort) {
            case RECENT -> Comparator.comparing(AdminMediaObject::lastModified).reversed();
            case OLDEST -> Comparator.comparing(AdminMediaObject::lastModified);
            case HEAVIEST -> Comparator.comparingLong(AdminMediaObject::sizeBytes).reversed();
        };
        return order.thenComparing(AdminMediaObject::key);
    }
}
