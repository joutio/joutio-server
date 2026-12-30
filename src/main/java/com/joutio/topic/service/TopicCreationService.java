package com.joutio.topic.service;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.TopicSheet;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * L'enregistrement d'un nouveau sujet : le brouillon, puis tout ce que son créateur a saisi, en une seule transaction.
 * Chaque saisie passe par la même règle que sur un sujet existant ; une seule refusée, rien n'est créé.
 */
@Service
@Transactional(isolation = Isolation.SERIALIZABLE)
@Retryable(includes = {TransientDataAccessException.class, DataIntegrityViolationException.class}, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class TopicCreationService {

    private final TopicService topics;
    private final QuestionService questions;
    private final TopicTeamService team;

    public TopicIdentifier create(PlayerIdentifier creator, TopicSheet sheet) {
        TopicIdentifier id = topics.create(creator);
        sheet.names().forEach((language, name) -> topics.rename(id, creator, language, name));
        sheet.descriptions().forEach((language, description) -> topics.describe(id, creator, language, description));
        if (sheet.category() != null) {
            topics.categorize(id, creator, sheet.category());
        }
        if (sheet.bannerUrl() != null) {
            topics.changeBanner(id, creator, sheet.bannerUrl());
        }
        if (sheet.pictogramUrl() != null) {
            topics.changePictogram(id, creator, sheet.pictogramUrl());
        }
        sheet.titles().forEach((language, titles) -> topics.retitle(id, creator, language, titles));
        sheet.questions().forEach(it -> questions.create(id, creator, it.wordings(), it.correct(), it.imageUrl()));
        sheet.members().forEach((member, role) -> team.add(id, creator, member, role));
        return id;
    }
}
