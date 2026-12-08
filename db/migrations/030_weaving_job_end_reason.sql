SET search_path TO factory;

ALTER TABLE weaving_job ADD COLUMN IF NOT EXISTS end_reason TEXT;
