package com.joutio.screen.service;

import com.joutio.player.aggregate.Follow;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.FollowService;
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
        Sort.Direction direction = sort == SocialSort.RECENT ? Sort.Direction.DESC : Sort.Direction.ASC;
        PageRequest request = PageRequest.of(page, size, Sort.by(direction, "since"));
        Page<Follow> followed = tab == SocialTab.FOLLOWING ? follows.followedBy(me, text, request) : follows.followersOf(me, text, request);
        List<PlayerRowItem> lines = rows.of(followed.stream()
                .map(follow -> (tab == SocialTab.FOLLOWING ? follow.getFollowed() : follow.getFollower()).getId())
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
