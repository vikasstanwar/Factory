SET search_path TO factory;

ALTER TABLE daily_production ADD COLUMN IF NOT EXISTS comment TEXT;
