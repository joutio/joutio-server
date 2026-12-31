package com.joutio.moderation.valueobject;

import com.joutio.moderation.problem.ContentNoticeProblem.ContentNoticeIncomplete;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/** Un texte exigé dans la notification d'un contenu illicite. */
public record NoticeText(String text) implements ValueObject {

    public NoticeText(@Nullable String text) {
        if (text == null || text.isBlank()) {
            throw new ContentNoticeIncomplete();
        }
        this.text = text.strip();
    }
}
