package com.personal.springlessons.component.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Instant;

import com.personal.springlessons.service.history.HistoryRetentionService;
import com.personal.springlessons.util.Constants;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/** The job runs through the ShedLock proxy, with the lock table created by Flyway. */
@SpringBootTest
class HistoryRetentionSchedulerTest {

  private static final String LOCK_TABLE = "spring_app.shedlock";

  @Autowired
  private HistoryRetentionScheduler historyRetentionScheduler;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @MockitoSpyBean
  private HistoryRetentionService historyRetentionService;

  @AfterEach
  void releaseLock() {
    this.jdbcTemplate.update(
        "UPDATE " + LOCK_TABLE + " SET lock_until = timezone('utc', now()) WHERE name = ?",
        Constants.LOCK_HISTORY_RETENTION);
  }

  private <T> T lockColumn(String expression, Class<T> type) {
    return this.jdbcTemplate.queryForObject(
        "SELECT " + expression + " FROM " + LOCK_TABLE + " WHERE name = ?", type,
        Constants.LOCK_HISTORY_RETENTION);
  }

  @Test
  void givenFreeLock_whenDeleteOldHistory_thenRunTheJobAndReleaseTheLock() {
    this.historyRetentionScheduler.deleteOldHistory();

    verify(this.historyRetentionService).deleteRevisionsBefore(any(Instant.class));
    assertThat(this.lockColumn("locked_by", String.class)).isNotBlank();
    // lock-at-least-for is 0s in the tests, so the lock ends with the job.
    assertThat(this.lockColumn("lock_until <= timezone('utc', now())", Boolean.class)).isTrue();
  }

  @Test
  void givenLockHeldByAnotherInstance_whenDeleteOldHistory_thenSkipTheJob() {
    // The first run creates the lock row, then another instance takes the lock.
    this.historyRetentionScheduler.deleteOldHistory();
    clearInvocations(this.historyRetentionService);
    this.jdbcTemplate.update("UPDATE " + LOCK_TABLE
        + " SET lock_until = timezone('utc', now()) + interval '1 hour', locked_by = ?"
        + " WHERE name = ?", "another-instance", Constants.LOCK_HISTORY_RETENTION);

    this.historyRetentionScheduler.deleteOldHistory();

    verify(this.historyRetentionService, never()).deleteRevisionsBefore(any(Instant.class));
    assertThat(this.lockColumn("locked_by", String.class)).isEqualTo("another-instance");
  }
}
