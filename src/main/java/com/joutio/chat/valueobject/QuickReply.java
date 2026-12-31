package com.joutio.chat.valueobject;

import java.util.Arrays;
import java.util.List;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Une phrase toute faite, et le moment où elle se propose. L'app en écrit le texte, dans la langue du lecteur. */
@Getter
@RequiredArgsConstructor
public enum QuickReply {
    HELLO(ChatMoment.ROOM), ARE_YOU_READY(ChatMoment.ROOM), COMING(ChatMoment.ROOM), TWO_MINUTES(ChatMoment.ROOM), GOOD_LUCK(ChatMoment.ROOM),
    WELL_PLAYED(ChatMoment.RESULT), GOOD_GAME(ChatMoment.RESULT), THANKS(ChatMoment.RESULT), UNLUCKY(ChatMoment.RESULT), PLAY_AGAIN(ChatMoment.RESULT),
    SEE_YOU(ChatMoment.RESULT);

    private final ChatMoment moment;

    public static List<QuickReply> at(ChatMoment moment) {
        return Arrays.stream(values()).filter(reply -> reply.moment == moment).toList();
    }
}
