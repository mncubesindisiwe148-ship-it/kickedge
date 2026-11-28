-- Betway 1X2 prices carried in the football-data.co.uk fixtures file (optional).
ALTER TABLE fixture ADD COLUMN odds_bw_home DOUBLE PRECISION;
ALTER TABLE fixture ADD COLUMN odds_bw_draw DOUBLE PRECISION;
ALTER TABLE fixture ADD COLUMN odds_bw_away DOUBLE PRECISION;
ALTER TABLE fixture ADD COLUMN odds_updated_at TIMESTAMP WITH TIME ZONE;
