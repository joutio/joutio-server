package com.joutio.moderation.repository;

import com.joutio.moderation.aggregate.BugReport;
import com.joutio.moderation.identifier.BugReportIdentifier;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Repository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;

public interface BugReports extends Repository<BugReport, BugReportIdentifier> {

    BugReport save(BugReport bug);

    Optional<BugReport> findById(BugReportIdentifier id);

    List<BugReport> findByReporter(Association<Player, PlayerIdentifier> reporter);

    Page<BugReport> findByClosedAtIsNull(Pageable page);

    Page<BugReport> findByClosedAtIsNotNull(Pageable page);

    long countByClosedAtIsNull();

    /** Parmi ces adresses, celles d'une capture. */
    @Query("select b.screenshotUrl from BugReport b where b.screenshotUrl in :urls")
    Collection<String> screenshotsAmong(Collection<String> urls);
}
