-- V2 creates grafanareader with an empty password, which PostgreSQL stores as NULL, and V9 sets the real one.
ALTER ROLE grafanareader WITH PASSWORD NULL;
