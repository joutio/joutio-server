package com.joutio.topic.service;

import com.joutio.identity.aggregate.Account;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.repository.Topics;
import com.joutio.topic.valueobject.CreatorStanding;
import com.joutio.topic.valueobject.Requester;
import com.joutio.topic.valueobject.TopicPlan;
import com.joutio.topic.valueobject.TopicStatus;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.ddd.types.Association;
import org.springframework.transaction.annotation.Transactional;

/** Ce qu'un sujet ne sait pas d'un joueur : ses droits d'administration, son plan et ses sujets publiés. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
class CreatorService {

    private final Topics topics;
    private final AccountService accounts;

    Requester requester(PlayerIdentifier player) {
        AccountIdentifier account = new AccountIdentifier(player.id());
        boolean staff = accounts.find(account).map(Account::isStaff).orElse(false);
        return new Requester(player, staff, accounts.premium(account));
    }

    CreatorStanding standing(PlayerIdentifier creator) {
        TopicPlan plan = TopicPlan.of(accounts.premium(new AccountIdentifier(creator.id())));
        return new CreatorStanding(plan, topics.countByCreatorAndStatus(Association.forId(creator), TopicStatus.PUBLISHED));
    }
}
