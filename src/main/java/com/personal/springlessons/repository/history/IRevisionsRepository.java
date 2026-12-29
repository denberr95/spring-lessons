package com.personal.springlessons.repository.history;

import com.personal.springlessons.model.entity.revision.CustomRevisionEntity;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Deletes the Envers revisions older than a timestamp. Every audit table references
 * {@code history.revinfo}: a new audited entity needs its own delete here, before
 * {@link #deleteRevisionsBefore(long)}, otherwise its foreign key makes the job fail.
 */
public interface IRevisionsRepository extends Repository<CustomRevisionEntity, Integer> {

  @Modifying
  @Query(value = """
      DELETE FROM history.books_audit
      WHERE rev IN (SELECT rev FROM history.revinfo WHERE revtstmp < :cutoff)
      """, nativeQuery = true)
  int deleteBooksAuditBefore(@Param("cutoff") long cutoffEpochMillis);

  @Modifying
  @Query("DELETE FROM CustomRevisionEntity r WHERE r.revtstmp < :cutoff")
  int deleteRevisionsBefore(@Param("cutoff") long cutoffEpochMillis);
}
