package com.joutio.moderation.repository;

import com.joutio.moderation.aggregate.ReportedPlayer;
import com.joutio.moderation.entity.PlayerReport;
import com.joutio.moderation.identifier.PlayerReportIdentifier;
import com.joutio.moderation.identifier.ReportedPlayerIdentifier;
import com.joutio.moderation.valueobject.PlayerReasonCount;
import com.joutio.moderation.valueobject.PlayerReportReason;
import com.joutio.moderation.valueobject.ReportStatus;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface ReportedPlayers extends Repository<ReportedPlayer, ReportedPlayerIdentifier> {

    ReportedPlayer save(ReportedPlayer reported);

    void delete(ReportedPlayer reported);

    Optional<ReportedPlayer> findById(ReportedPlayerIdentifier id);

    Optional<ReportedPlayer> findByPlayer(Association<Player, PlayerIdentifier> player);

    @Query("select distinct p from ReportedPlayer p join p.reports r where r.reporter = :reporter")
    List<ReportedPlayer> findByReporter(Association<Player, PlayerIdentifier> reporter);

    @Query("select p from ReportedPlayer p join p.reports r where r.id = :report")
    Optional<ReportedPlayer> findByReport(PlayerReportIdentifier report);

    @Query("select count(distinct p.id) from ReportedPlayer p join p.reports r where r.status = :status")
    long countPlayers(ReportStatus status);

    @Query("select count(r) from ReportedPlayer p join p.reports r where p.player = :player and r.status in :statuses")
    int countReports(Association<Player, PlayerIdentifier> player, Collection<ReportStatus> statuses);

    @Query("""
            select r from ReportedPlayer p join p.reports r where p.player = :player and r.status in :statuses
            and exists (select 1 from r.reasons reason where reason in :reasons) order by r.reportedAt desc, r.id""")
    Page<PlayerReport> findReports(Association<Player, PlayerIdentifier> player, Collection<ReportStatus> statuses,
                                   Collection<PlayerReportReason> reasons, Pageable page);

    @Query("""
            select new com.joutio.moderation.valueobject.PlayerReasonCount(reason, count(r)) from ReportedPlayer p join p.reports r join r.reasons reason
            where p.player = :player and r.status in :statuses group by reason order by count(r) desc, reason""")
    List<PlayerReasonCount> countReasons(Association<Player, PlayerIdentifier> player, Collection<ReportStatus> statuses);

    @Query("select distinct p from ReportedPlayer p join p.reports r join r.reasons reason where reason in :reasons and r.status in :statuses")
    List<ReportedPlayer> findReportedFor(Collection<PlayerReportReason> reasons, Collection<ReportStatus> statuses);
}
