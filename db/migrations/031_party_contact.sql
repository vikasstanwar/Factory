SET search_path TO factory;

CREATE TABLE IF NOT EXISTS party_contact (
    id TEXT PRIMARY KEY,
    party_id TEXT NOT NULL REFERENCES party(id),
    name TEXT NOT NULL,
    phone TEXT NOT NULL
);
