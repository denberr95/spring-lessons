package com.personal.springlessons.service.history;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.personal.springlessons.model.entity.books.BooksEntity;
import com.personal.springlessons.model.lov.Channel;
import com.personal.springlessons.model.lov.Genre;
import com.personal.springlessons.repository.books.IBooksRepository;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/** Envers creates real revisions; the test moves some of them back in time. */
@SpringBootTest
class HistoryRetentionServiceTest {

  private static final Duration MAX_AGE = Duration.ofDays(10);

  @Autowired
  private HistoryRetentionService historyRetentionService;

  @Autowired
  private IBooksRepository booksRepository;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @AfterEach
  void cleanup() {
    this.booksRepository.deleteAll();
  }

  private BooksEntity saveBook(String name) {
    BooksEntity book = new BooksEntity();
    book.setName(name);
    book.setPublicationDate(LocalDate.now());
    book.setNumberOfPages(100);
    book.setChannel(Channel.NA);
    book.setGenre(Genre.NA);
    return this.booksRepository.save(book);
  }

  private List<Integer> revisionsOf(UUID bookId) {
    return this.jdbcTemplate.queryForList(
        "SELECT rev FROM history.books_audit WHERE id = ? ORDER BY rev", Integer.class, bookId);
  }

  private int countRevisionsIn(List<Integer> revisions) {
    return revisions.stream().mapToInt(rev -> this.jdbcTemplate
        .queryForObject("SELECT count(*) FROM history.revinfo WHERE rev = ?", Integer.class, rev))
        .sum();
  }

  @Test
  void givenRevisionsOlderThanTheCutoff_whenDelete_thenDeleteThemWithTheirAuditRows() {
    BooksEntity oldBook = this.saveBook("History-Retention-Old");
    BooksEntity recentBook = this.saveBook("History-Retention-Recent");
    List<Integer> oldRevisions = this.revisionsOf(oldBook.getId());
    Instant cutoff = Instant.now().minus(MAX_AGE);
    this.jdbcTemplate.update(
        "UPDATE history.revinfo SET revtstmp = ? WHERE rev IN "
            + "(SELECT rev FROM history.books_audit WHERE id = ?)",
        cutoff.minus(Duration.ofDays(1)).toEpochMilli(), oldBook.getId());

    int deleted = this.historyRetentionService.deleteRevisionsBefore(cutoff);

    assertThat(deleted).isGreaterThanOrEqualTo(oldRevisions.size());
    assertThat(this.revisionsOf(oldBook.getId())).isEmpty();
    assertThat(this.countRevisionsIn(oldRevisions)).isZero();
    assertThat(this.revisionsOf(recentBook.getId())).isNotEmpty();
  }

  @Test
  void givenNoRevisionBeforeTheCutoff_whenDelete_thenKeepTheHistory() {
    BooksEntity book = this.saveBook("History-Retention-Kept");
    List<Integer> revisions = this.revisionsOf(book.getId());

    int deleted = this.historyRetentionService.deleteRevisionsBefore(Instant.EPOCH);

    assertThat(deleted).isZero();
    assertThat(this.revisionsOf(book.getId())).containsExactlyElementsOf(revisions);
    assertThat(this.countRevisionsIn(revisions)).isEqualTo(revisions.size());
  }
}
