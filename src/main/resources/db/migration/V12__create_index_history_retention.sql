-- The history retention job deletes the revisions older than a timestamp every 5 minutes.
CREATE INDEX IF NOT EXISTS idx_revinfo_revtstmp ON history.revinfo (revtstmp);
-- Deleting a revision looks up the audit rows that reference it: the primary key of books_audit starts with id.
CREATE INDEX IF NOT EXISTS idx_books_audit_rev ON history.books_audit (rev);
