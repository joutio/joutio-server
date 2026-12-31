package com.joutio.chat.valueobject;

import com.joutio.chat.problem.ChatProblem.NotAnEmote;
import com.joutio.collection.valueobject.Cosmetic;
import com.joutio.collection.valueobject.CosmeticType;
import org.jmolecules.ddd.types.ValueObject;

/** Ce que dit un message : un code, jamais un texte. */
public sealed interface MessageContent {

    record EmoteMessage(Cosmetic emote) implements MessageContent, ValueObject {

        public EmoteMessage {
            if (emote.getType() != CosmeticType.EMOTE) {
                throw new NotAnEmote(emote);
            }
        }
    }

    record QuickReplyMessage(QuickReply quickReply) implements MessageContent, ValueObject {}
}
