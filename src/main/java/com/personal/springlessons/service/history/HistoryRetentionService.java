package com.personal.springlessons.service.history;

import java.time.Instant;

import com.personal.springlessons.repository.history.IRevisionsRepository;
import com.personal.springlessons.util.Constants;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import io.micrometer.observation.annotation.Observed;

@Service
public class HistoryRetentionService {

  private static final Logger log = LoggerFactory.getLogger(HistoryRetentionService.class);

  private final IRevisionsRepository revisionsRepository;
  private final ObservationRegistry observationRegistry;

  public HistoryRetentionService(IRevisionsRepository revisionsRepository,
      ObservationRegistry observationRegistry) {
    this.revisionsRepository = revisionsRepository;
    this.observationRegistry = observationRegistry;
  }

  /**
   * Deletes, in one transaction, the revisions created before the cutoff and the audit rows of
   * those revisions. The entities lose the history before the cutoff: one without later changes has
   * no history left.
   *
   * @return the number of deleted revisions
   */
  @Transactional
  @Observed(name = "history.retention", contextualName = "delete-old-history")
  public int deleteRevisionsBefore(final Instant cutoff) {
    long cutoffEpochMillis = cutoff.toEpochMilli();
    int booksAudit = this.revisionsRepository.deleteBooksAuditBefore(cutoffEpochMillis);
    int revisions = this.revisionsRepository.deleteRevisionsBefore(cutoffEpochMillis);

    Observation current = this.observationRegistry.getCurrentObservation();
    if (current != null) {
      current.highCardinalityKeyValue(Constants.SPAN_KEY_HISTORY_CUTOFF, cutoff.toString());
      current.highCardinalityKeyValue(Constants.SPAN_KEY_TOTAL_REVISIONS,
          String.valueOf(revisions));
    }
    log.info("Deleted '{}' revisions and '{}' books audit rows created before '{}'", revisions,
        booksAudit, cutoff);
    return revisions;
  }
}
