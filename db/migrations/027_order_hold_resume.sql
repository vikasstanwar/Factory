SET search_path TO factory;

ALTER TABLE order_hold ADD COLUMN IF NOT EXISTS resume_note TEXT NOT NULL DEFAULT '';
