package com.joutio.moderation.web;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.http.HttpStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import com.joutio.player.identifier.PlayerIdentifier;
import org.springframework.web.bind.annotation.PostMapping;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.servlet.http.HttpServletRequest;
import com.joutio.moderation.aggregate.ContentNotice;
import com.joutio.moderation.identifier.ContentNoticeIdentifier;
import com.joutio.moderation.service.ContentNoticeService;
import com.joutio.moderation.valueobject.NoticeCategory;
import com.joutio.moderation.valueobject.NoticeDecision;
import com.joutio.moderation.valueobject.NoticeStatus;
import com.joutio.moderation.valueobject.NotifierQuality;
import java.time.Instant;
import org.jmolecules.ddd.types.Association;

/** La notification d'un contenu illicite, ouverte à tous, et la décision du staff. */
@RestController
@RequiredArgsConstructor
class ContentNoticeController {

    private final ContentNoticeService notices;

    @PostMapping("/api/public/content-notices")
    @ResponseStatus(HttpStatus.ACCEPTED)
    ContentNoticeReceipt submit(@RequestAttribute(required = false) @Nullable PlayerIdentifier me,
                                @Valid @RequestBody SubmitContentNoticeRequest request, HttpServletRequest http) {
        String forwarded = http.getHeader("X-Forwarded-For");
        String address = forwarded == null || forwarded.isBlank() ? http.getRemoteAddr() : forwarded.split(",")[0].strip();
        boolean trapped = request.website() != null && !request.website().isBlank();
        return new ContentNoticeReceipt(notices.receive(request.name(), request.email(), request.quality(), request.contentUrl(),
                request.category(), request.description(), request.rightsEvidence(), request.goodFaith(), trapped, address, me));
    }

    @PostMapping("/api/admin/content-notices/{id}/decision")
    ContentNoticeEntry decide(@RequestAttribute PlayerIdentifier me, @PathVariable ContentNoticeIdentifier id,
                              @Valid @RequestBody DecideContentNoticeRequest request) {
        return ContentNoticeEntry.of(notices.decide(id, request.decision(), request.reason(), me));
    }

    record SubmitContentNoticeRequest(@NotBlank @Size(max = 160) String name, @NotBlank @Email @Size(max = 254) String email,
                                      @NotNull NotifierQuality quality, @NotBlank @Size(max = 1024) String contentUrl,
                                      @NotNull NoticeCategory category, @NotBlank @Size(min = 20, max = 4000) String description,
                                      @Size(max = 2000) @Nullable String rightsEvidence, boolean goodFaith,
                                      @Size(max = 200) @Nullable String website) {

        /** Un champ vide se refuse avant la validation, avec son code. */
        SubmitContentNoticeRequest {
            if (blank(name) || blank(email) || quality == null || blank(contentUrl) || category == null || blank(description)) {
                throw ContentNotice.invalid();
            }
        }

        private static boolean blank(@Nullable String value) {
            return value == null || value.isBlank();
        }
    }

    record DecideContentNoticeRequest(@NotNull NoticeDecision decision, @NotBlank @Size(max = 1000) String reason) {}

    record ContentNoticeReceipt(ContentNoticeIdentifier id) {}

    record ContentNoticeEntry(ContentNoticeIdentifier id, NoticeStatus status, String notifierName, String notifierEmail,
                              NotifierQuality notifierQuality, String contentUrl, NoticeCategory category, String description,
                              @Nullable String rightsEvidence, boolean goodFaith, @Nullable PlayerIdentifier reporterUserId,
                              Instant receivedAt, @Nullable Instant decidedAt, @Nullable PlayerIdentifier decidedBy,
                              @Nullable NoticeDecision decision, @Nullable String decisionReason) {

        static ContentNoticeEntry of(ContentNotice notice) {
            return new ContentNoticeEntry(notice.getId(), notice.getStatus(), notice.getNotifierName(), notice.getNotifierEmail(),
                    notice.getNotifierQuality(), notice.getContentUrl(), notice.getCategory(), notice.getDescription(),
                    notice.getRightsEvidence(), notice.isGoodFaith(), player(notice.getReporterUserId()), notice.getReceivedAt(),
                    notice.getDecidedAt(), player(notice.getDecidedBy()), notice.getDecision(), notice.getDecisionReason());
        }

        private static @Nullable PlayerIdentifier player(@Nullable Association<?, PlayerIdentifier> player) {
            return player == null ? null : player.getId();
        }
    }
}
