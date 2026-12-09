CREATE EXTENSION IF NOT EXISTS vector;

-- Perfil de torcedor (extensão de domínio para User)
CREATE TABLE IF NOT EXISTS fan_profile (
  user_id BIGINT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
  favorite_team VARCHAR(255) NOT NULL,
  followed_teams TEXT[],
  followed_leagues TEXT[]
);

-- Vínculo usuário-grupo (estado-alvo: id composto por user_id + group_id)
CREATE INDEX IF NOT EXISTS idx_user_fan_group_user_id ON user_fan_group(user_id);
CREATE INDEX IF NOT EXISTS idx_user_fan_group_group_id ON user_fan_group(group_id);

-- Colunas de conta/identidade em users (núcleo genérico)
ALTER TABLE users ADD COLUMN IF NOT EXISTS google_subject VARCHAR(255);
ALTER TABLE users ADD COLUMN IF NOT EXISTS verification_level VARCHAR(30) NOT NULL DEFAULT 'NAO_VERIFICADO';
ALTER TABLE users ADD COLUMN IF NOT EXISTS institutional_domain VARCHAR(255);
CREATE UNIQUE INDEX IF NOT EXISTS uq_users_google_subject ON users(google_subject) WHERE google_subject IS NOT NULL;

-- Posts
ALTER TABLE posts ADD COLUMN IF NOT EXISTS post_type VARCHAR(20);
ALTER TABLE posts ADD COLUMN IF NOT EXISTS keywords TEXT[];

-- Social / recomendações
CREATE TABLE IF NOT EXISTS user_follows (
  follower_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  followed_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  followed_teams TEXT[],
  followed_leagues TEXT[],
  follow_embedding vector(1024),
  created_at TIMESTAMPTZ DEFAULT now(),
  PRIMARY KEY (follower_id, followed_id),
  CONSTRAINT ck_no_self_follow CHECK (follower_id <> followed_id)
);
ALTER TABLE user_follows ADD COLUMN IF NOT EXISTS followed_teams TEXT[];
ALTER TABLE user_follows ADD COLUMN IF NOT EXISTS followed_leagues TEXT[];
ALTER TABLE user_follows ADD COLUMN IF NOT EXISTS follow_embedding vector(1024);
ALTER TABLE user_follows ADD COLUMN IF NOT EXISTS created_at TIMESTAMPTZ;
ALTER TABLE user_follows ALTER COLUMN created_at SET DEFAULT now();

CREATE TABLE IF NOT EXISTS group_follows (
  follower_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  group_id VARCHAR(255) NOT NULL REFERENCES fan_group(group_id) ON DELETE CASCADE,
  created_at TIMESTAMPTZ DEFAULT now(),
  PRIMARY KEY (follower_id, group_id)
);
ALTER TABLE group_follows ADD COLUMN IF NOT EXISTS created_at TIMESTAMPTZ;
ALTER TABLE group_follows ALTER COLUMN created_at SET DEFAULT now();

CREATE TABLE IF NOT EXISTS post_likes (
  user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  post_id BIGINT NOT NULL REFERENCES posts(id) ON DELETE CASCADE,
  created_at TIMESTAMP NOT NULL DEFAULT now(),
  PRIMARY KEY (user_id, post_id)
);

-- Vetores
CREATE TABLE IF NOT EXISTS user_vectors (
  user_id BIGINT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
  embedding vector(1024) NOT NULL
);
CREATE TABLE IF NOT EXISTS group_vectors (
  group_id VARCHAR(255) PRIMARY KEY REFERENCES fan_group(group_id) ON DELETE CASCADE,
  embedding vector(1024) NOT NULL
);
CREATE TABLE IF NOT EXISTS post_vectors (
  post_id BIGINT PRIMARY KEY REFERENCES posts(id) ON DELETE CASCADE,
  embedding vector(1024) NOT NULL
);

-- Jogos (API-Football v3 /fixtures)
CREATE TABLE IF NOT EXISTS matches (
  id BIGINT PRIMARY KEY,
  league_name VARCHAR(255) NOT NULL,
  league_season INTEGER,
  home_team VARCHAR(255) NOT NULL,
  away_team VARCHAR(255) NOT NULL,
  match_date TIMESTAMPTZ,
  venue TEXT,
  status VARCHAR(50),
  round VARCHAR(255),
  home_goals INTEGER,
  away_goals INTEGER
);
CREATE INDEX IF NOT EXISTS idx_matches_league_date ON matches(league_name, match_date);
CREATE TABLE IF NOT EXISTS match_vectors (
  match_id BIGINT PRIMARY KEY REFERENCES matches(id) ON DELETE CASCADE,
  embedding vector(1024) NOT NULL
);
CREATE TABLE IF NOT EXISTS match_league_refresh (
  league_name VARCHAR(255) PRIMARY KEY,
  refreshed_at TIMESTAMP NOT NULL
);

-- Descoberta / curtidas
CREATE TABLE IF NOT EXISTS user_discovery_vectors (
  user_id BIGINT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
  embedding vector(1024) NOT NULL
);
CREATE TABLE IF NOT EXISTS user_like_vectors (
  user_id BIGINT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
  embedding vector(1024) NOT NULL
);

-- Fila de indexação
CREATE TABLE IF NOT EXISTS indexing_jobs (
  entity_type VARCHAR(10) NOT NULL,
  entity_id VARCHAR(255) NOT NULL,
  version BIGINT NOT NULL DEFAULT 1,
  status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
  attempts INTEGER NOT NULL DEFAULT 0,
  available_at TIMESTAMP NOT NULL DEFAULT now(),
  lease_until TIMESTAMP,
  PRIMARY KEY (entity_type, entity_id)
);
