ALTER TABLE ai_model_configs
  ADD COLUMN native_search TINYINT NOT NULL DEFAULT 0,
  ADD COLUMN is_search_default TINYINT NOT NULL DEFAULT 0,
  ADD COLUMN search_strategy VARCHAR(8) NOT NULL DEFAULT 'turbo',
  ADD UNIQUE KEY uk_ai_search_default ((IF(is_search_default = 1, 1, NULL)));

CREATE TABLE ai_search_lock (
  id INT PRIMARY KEY
);
INSERT INTO ai_search_lock VALUES (1);

CREATE TABLE ai_search_calls (
  id CHAR(26) PRIMARY KEY,
  started_at DATETIME(3) NOT NULL,
  actor_id CHAR(26) NOT NULL,
  origin VARCHAR(16) NOT NULL,
  model VARCHAR(128),
  strategy VARCHAR(8),
  route VARCHAR(30) NOT NULL,
  outcome VARCHAR(40) NOT NULL,
  result_count INT NOT NULL DEFAULT 0,
  fee_milli INT NOT NULL DEFAULT 0,
  input_tokens INT NOT NULL DEFAULT 0,
  output_tokens INT NOT NULL DEFAULT 0,
  INDEX idx_search_time (started_at),
  INDEX idx_search_actor (actor_id,started_at)
);
