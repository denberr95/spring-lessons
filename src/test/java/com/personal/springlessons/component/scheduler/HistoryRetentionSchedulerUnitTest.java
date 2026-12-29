package com.personal.springlessons.component.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.Duration;
import java.time.Instant;

import com.personal.springlessons.config.AppPropertiesConfig;
import com.personal.springlessons.service.history.HistoryRetentionService;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import net.javacrumbs.shedlock.core.LockAssert;

@ExtendWith(MockitoExtension.class)
class HistoryRetentionSchedulerUnitTest {

  private static final Duration MAX_AGE = Duration.ofDays(10);

  @Mock
  private HistoryRetentionService historyRetentionService;

  private HistoryRetentionScheduler scheduler;

  @BeforeEach
  void setUp() {
    AppPropertiesConfig.HistoryRetention historyRetention =
        new AppPropertiesConfig.HistoryRetention();
    historyRetention.setMaxAge(MAX_AGE);
    AppPropertiesConfig appPropertiesConfig = new AppPropertiesConfig();
    appPropertiesConfig.setHistoryRetention(historyRetention);
    this.scheduler =
        new HistoryRetentionScheduler(this.historyRetentionService, appPropertiesConfig);
    // Without the ShedLock proxy no lock is held: let LockAssert pass on this thread.
    LockAssert.TestHelper.makeAllAssertsPass(true);
  }

  @AfterEach
  void tearDown() {
    LockAssert.TestHelper.makeAllAssertsPass(false);
  }

  @Test
  void givenMaxAge_whenDeleteOldHistory_thenDeleteTheRevisionsOlderThanTheMaxAge() {
    Instant before = Instant.now();
    this.scheduler.deleteOldHistory();
    Instant after = Instant.now();

    ArgumentCaptor<Instant> cutoff = ArgumentCaptor.forClass(Instant.class);
    verify(this.historyRetentionService).deleteRevisionsBefore(cutoff.capture());
    assertThat(cutoff.getValue()).isBetween(before.minus(MAX_AGE), after.minus(MAX_AGE));
  }

  @Test
  void givenNoLock_whenDeleteOldHistory_thenFailAndDeleteNothing() {
    LockAssert.TestHelper.makeAllAssertsPass(false);

    assertThrows(IllegalStateException.class, () -> this.scheduler.deleteOldHistory());

    verifyNoInteractions(this.historyRetentionService);
  }
}
