package com.joutio.chat.problem;

import com.joutio.collection.valueobject.Cosmetic;
import com.joutio.shared.problem.Problem;
import java.util.Map;
import org.springframework.http.HttpStatus;

/** Les refus d'un fil de discussion. */
public abstract sealed class ChatProblem extends Problem {

    private ChatProblem(HttpStatus status, String type, String detail) {
        super(status, type, detail);
    }

    private ChatProblem(HttpStatus status, String type, String detail, Map<String, Object> context) {
        super(status, type, detail, context);
    }

    public static final class ChatUnavailable extends ChatProblem {

        public ChatUnavailable() {
            super(HttpStatus.CONFLICT, "urn:joutio:chat:unavailable", "There is nobody to talk to here");
        }
    }

    public static final class NotInChat extends ChatProblem {

        public NotInChat() {
            super(HttpStatus.FORBIDDEN, "urn:joutio:chat:notInChat", "This player does not take part in this chat");
        }
    }

    public static final class ChatEnded extends ChatProblem {

        public ChatEnded() {
            super(HttpStatus.CONFLICT, "urn:joutio:chat:ended", "This chat is over");
        }
    }

    public static final class ReplyAwaited extends ChatProblem {

        public ReplyAwaited() {
            super(HttpStatus.CONFLICT, "urn:joutio:chat:replyAwaited", "The opponent has to reply first");
        }
    }

    public static final class EmoteNotUsable extends ChatProblem {

        public EmoteNotUsable(Cosmetic emote) {
            super(HttpStatus.FORBIDDEN, "urn:joutio:chat:emoteNotUsable", "This player cannot use this emote",
                    Map.of("emote", emote));
        }
    }

    public static final class NotAnEmote extends ChatProblem {

        public NotAnEmote(Cosmetic cosmetic) {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:request:invalidParameter", "This cosmetic is not an emote",
                    Map.of("emote", cosmetic));
        }
    }

    public static final class MessageUnreadable extends ChatProblem {

        public MessageUnreadable() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:request:invalidParameter", "A message is an emote or a quick reply");
        }
    }
}
