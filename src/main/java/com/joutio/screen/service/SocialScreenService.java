package com.joutio.screen.service;

import com.joutio.player.aggregate.Follow;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.FollowService;
import com.joutio.player.valueobject.FollowFilter;
import com.joutio.player.valueobject.FollowSide;
import com.joutio.screen.view.PlayerRowItem;
import com.joutio.screen.view.SocialScreen;
import com.joutio.screen.view.SocialSort;
import com.joutio.screen.view.SocialTab;
import com.joutio.shared.valueobject.SearchResponse;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

/** Les joueurs du Social : abonnements, abonnés, ou tous. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class SocialScreenService {

    private final FollowService follows;
    private final PlayerRowService rows;

    public SocialScreen of(PlayerIdentifier me, SocialTab tab, String text, SocialSort sort, int page, int size) {
        FollowSide side = switch (tab) {
            case ALL -> FollowSide.ALL;
            case FOLLOWING -> FollowSide.FOLLOWED;
            case FOLLOWERS -> FollowSide.FOLLOWERS;
        };
        Page<Follow> followed = switch (sort) {
            case PRESENCE -> follows.page(new FollowFilter(side, me, text, rows.mostAvailable(listed(me, side))), PageRequest.of(page, size));
            case RECENT -> follows.page(new FollowFilter(side, me, text), PageRequest.of(page, size, Sort.by("since").descending()));
            case OLDEST -> follows.page(new FollowFilter(side, me, text), PageRequest.of(page, size, Sort.by("since")));
        };
        List<PlayerRowItem> lines = rows.of(followed.stream().map(follow -> follow.other(me)).toList());
        SearchResponse<Follow> shape = SearchResponse.of(followed, Function.identity());
        return new SocialScreen(
                Math.toIntExact(follows.following(me)),
                Math.toIntExact(follows.followers(me)),
                tab,
                new SearchResponse<>(lines, shape.pageNumber(), shape.pageSize(), shape.totalElements(), shape.totalPages(), shape.sorts(),
                        shape.first(), shape.last(), shape.empty()));
    }

    private List<PlayerIdentifier> listed(PlayerIdentifier me, FollowSide side) {
        return switch (side) {
            case FOLLOWED -> follows.followedBy(me);
            case FOLLOWERS -> follows.followersOf(me);
            case ALL -> Stream.concat(follows.followedBy(me).stream(), follows.followersOf(me).stream()).distinct().toList();
        };
    }
}
