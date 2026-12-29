package com.personal.springlessons.component.scheduler;

import java.time.Instant;

import com.personal.springlessons.config.AppPropertiesConfig;
import com.personal.springlessons.service.history.HistoryRetentionService;
import com.personal.springlessons.util.Constants;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import net.javacrumbs.shedlock.core.LockAssert;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

/**
 * Deletes the Envers history older than {@code app-config.history-retention.max-age}. Every
 * instance schedules the job, and ShedLock lets only the one that takes the lock run it.
 */
@Component
public class HistoryRetentionScheduler {

  private final HistoryRetentionService historyRetentionService;
  private final AppPropertiesConfig appPropertiesConfig;

  public HistoryRetentionScheduler(HistoryRetentionService historyRetentionService,
      AppPropertiesConfig appPropertiesConfig) {
    this.historyRetentionService = historyRetentionService;
    this.appPropertiesConfig = appPropertiesConfig;
  }

  @Scheduled(cron = "${app-config.history-retention.cron}")
  @SchedulerLock(name = Constants.LOCK_HISTORY_RETENTION,
      lockAtMostFor = "${app-config.history-retention.lock-at-most-for}",
      lockAtLeastFor = "${app-config.history-retention.lock-at-least-for}")
  public void deleteOldHistory() {
    // Fails if the method runs without the lock, for example because the ShedLock proxy is missing.
    LockAssert.assertLocked();
    Instant cutoff =
        Instant.now().minus(this.appPropertiesConfig.getHistoryRetention().getMaxAge());
    this.historyRetentionService.deleteRevisionsBefore(cutoff);
  }
}
