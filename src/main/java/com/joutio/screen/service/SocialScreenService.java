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
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

/** Le Social : abonnements et abonnés. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class SocialScreenService {

    private final FollowService follows;
    private final PlayerRowService rows;

    public SocialScreen of(PlayerIdentifier me, SocialTab tab, String text, SocialSort sort, int page, int size) {
        FollowSide side = tab == SocialTab.FOLLOWING ? FollowSide.FOLLOWED : FollowSide.FOLLOWERS;
        Page<Follow> followed = switch (sort) {
            case PRESENCE -> follows.page(new FollowFilter(side, me, text, rows.mostAvailable(
                    side == FollowSide.FOLLOWED ? follows.followedBy(me) : follows.followersOf(me))), PageRequest.of(page, size));
            case RECENT -> follows.page(new FollowFilter(side, me, text), PageRequest.of(page, size, Sort.by("since").descending()));
            case OLDEST -> follows.page(new FollowFilter(side, me, text), PageRequest.of(page, size, Sort.by("since")));
        };
        List<PlayerRowItem> lines = rows.of(followed.stream()
                .map(follow -> (side == FollowSide.FOLLOWED ? follow.getFollowed() : follow.getFollower()).getId())
                .toList());
        SearchResponse<Follow> shape = SearchResponse.of(followed, Function.identity());
        return new SocialScreen(
                Math.toIntExact(follows.following(me)),
                Math.toIntExact(follows.followers(me)),
                tab,
                new SearchResponse<>(lines, shape.pageNumber(), shape.pageSize(), shape.totalElements(), shape.totalPages(), shape.sorts(),
                        shape.first(), shape.last(), shape.empty()));
    }
}
