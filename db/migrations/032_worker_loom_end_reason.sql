SET search_path TO factory;

ALTER TABLE worker_loom_assignment ADD COLUMN IF NOT EXISTS end_reason TEXT;
