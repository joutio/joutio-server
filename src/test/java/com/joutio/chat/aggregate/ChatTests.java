package com.joutio.chat.aggregate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.joutio.chat.problem.ChatProblem.ChatEnded;
import com.joutio.chat.problem.ChatProblem.NotAnEmote;
import com.joutio.chat.problem.ChatProblem.NotInChat;
import com.joutio.chat.problem.ChatProblem.ReplyAwaited;
import com.joutio.chat.valueobject.ChatMoment;
import com.joutio.chat.valueobject.ChatStatus;
import com.joutio.chat.valueobject.MessageContent;
import com.joutio.chat.valueobject.MessageContent.EmoteMessage;
import com.joutio.chat.valueobject.MessageContent.QuickReplyMessage;
import com.joutio.chat.valueobject.QuickReply;
import com.joutio.collection.valueobject.Cosmetic;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ChatTests {

    static final Instant NOW = Instant.parse("2026-12-31T10:00:00Z");
    static final PlayerIdentifier ADA = new PlayerIdentifier(UUID.randomUUID());
    static final PlayerIdentifier BOB = new PlayerIdentifier(UUID.randomUUID());
    static final MessageContent HELLO = new QuickReplyMessage(QuickReply.HELLO);
    static final MessageContent CLAP = new EmoteMessage(Cosmetic.CLAP_EMOTE);

    Chat chat = new Chat(new RoomIdentifier(UUID.randomUUID()), null, ADA, BOB, NOW);

    @Test
    void messagesKeepTheirOrderAndTheirContent() {
        chat.send(ADA, HELLO, NOW);
        chat.send(BOB, CLAP, NOW);
        assertThat(chat.getMessages()).extracting(it -> it.content()).containsExactly(HELLO, CLAP);
        assertThat(chat.getMessages()).extracting(it -> it.getNumber()).containsExactly(1, 2);
    }

    @Test
    void theFourthMessageInARowWaitsForAReply() {
        for (int i = 0; i < 3; i++) {
            chat.send(ADA, HELLO, NOW);
        }
        assertThat(chat.status(ADA, NOW)).isEqualTo(ChatStatus.REPLY_AWAITED);
        assertThat(chat.status(BOB, NOW)).isEqualTo(ChatStatus.OPEN);
        assertThatThrownBy(() -> chat.send(ADA, HELLO, NOW)).isInstanceOf(ReplyAwaited.class);
        chat.send(BOB, CLAP, NOW);
        chat.send(ADA, HELLO, NOW);
        assertThat(chat.getMessages()).hasSize(5);
    }

    @Test
    void aSilentChatEndsAfterSevenDays() {
        chat.send(ADA, HELLO, NOW);
        Instant almost = NOW.plus(Duration.ofDays(7)).minusSeconds(1);
        chat.send(BOB, HELLO, almost);
        Instant later = almost.plus(Duration.ofDays(7));
        assertThat(chat.status(ADA, later)).isEqualTo(ChatStatus.ENDED);
        assertThatThrownBy(() -> chat.send(ADA, HELLO, later)).isInstanceOf(ChatEnded.class);
        assertThat(chat.getMessages()).hasSize(2);
    }

    @Test
    void aChatNobodyStartedEndsToo() {
        assertThat(chat.status(ADA, NOW.plus(Duration.ofDays(7)))).isEqualTo(ChatStatus.ENDED);
    }

    @Test
    void onlyTheMessagesOfTheOpponentAreUnread() {
        chat.send(ADA, HELLO, NOW);
        chat.send(ADA, CLAP, NOW);
        assertThat(chat.unread(BOB)).isEqualTo(2);
        assertThat(chat.unread(ADA)).isZero();
        chat.read(BOB);
        assertThat(chat.unread(BOB)).isZero();
        chat.send(ADA, HELLO, NOW);
        assertThat(chat.unread(BOB)).isEqualTo(1);
    }

    @Test
    void theChatContinuesAfterTheGame() {
        assertThat(chat.moment()).isEqualTo(ChatMoment.ROOM);
        chat.continueAfter(new GameIdentifier(UUID.randomUUID()));
        assertThat(chat.moment()).isEqualTo(ChatMoment.RESULT);
    }

    @Test
    void erasedMessagesLeaveTheOthersInPlace() {
        chat.send(ADA, HELLO, NOW);
        chat.send(BOB, CLAP, NOW);
        chat.eraseMessagesOf(ADA);
        assertThat(chat.getMessages()).extracting(it -> it.content()).containsExactly(CLAP);
        assertThat(chat.unread(ADA)).isEqualTo(1);
    }

    @Test
    void aStrangerAndAnAvatarAreRefused() {
        assertThatThrownBy(() -> chat.send(new PlayerIdentifier(UUID.randomUUID()), HELLO, NOW)).isInstanceOf(NotInChat.class);
        assertThatThrownBy(() -> new EmoteMessage(Cosmetic.MICAH_AVATAR)).isInstanceOf(NotAnEmote.class);
    }
}
