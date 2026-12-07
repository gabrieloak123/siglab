CREATE EXTENSION IF NOT EXISTS vector;

-- Perfil de pesquisa (extensão de domínio para User)
CREATE TABLE IF NOT EXISTS researcher_profile (
  user_id BIGINT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
  interest_areas TEXT[],
  author_id VARCHAR(255),
  orcid VARCHAR(19)
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_researcher_profile_author_id
  ON researcher_profile(author_id) WHERE author_id IS NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_researcher_profile_orcid
  ON researcher_profile(orcid) WHERE orcid IS NOT NULL;

-- Vínculo usuário-grupo (estado-alvo: id composto por user_id + group_id)
CREATE INDEX IF NOT EXISTS idx_user_research_group_user_id ON user_research_group(user_id);
CREATE INDEX IF NOT EXISTS idx_user_research_group_group_id ON user_research_group(group_id);

-- Colunas de conta/identidade em users (núcleo genérico)
ALTER TABLE users ADD COLUMN IF NOT EXISTS google_subject VARCHAR(255);
ALTER TABLE users ADD COLUMN IF NOT EXISTS verification_level VARCHAR(30) NOT NULL DEFAULT 'NAO_VERIFICADO';
ALTER TABLE users ADD COLUMN IF NOT EXISTS institutional_domain VARCHAR(255);
CREATE UNIQUE INDEX IF NOT EXISTS uq_users_google_subject ON users(google_subject) WHERE google_subject IS NOT NULL;

-- Posts
ALTER TABLE posts ADD COLUMN IF NOT EXISTS post_type VARCHAR(20);
ALTER TABLE posts ADD COLUMN IF NOT EXISTS keywords TEXT[];

-- Social / recomendações
CREATE TABLE IF NOT EXISTS researcher_follows (
  follower_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  followed_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  PRIMARY KEY (follower_id, followed_id),
  CONSTRAINT ck_no_self_follow CHECK (follower_id <> followed_id)
);

CREATE TABLE IF NOT EXISTS group_follows (
  follower_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  group_id VARCHAR(255) NOT NULL REFERENCES research_group(group_id) ON DELETE CASCADE,
  created_at TIMESTAMPTZ DEFAULT now(),
  PRIMARY KEY (follower_id, group_id)
);
ALTER TABLE group_follows ADD COLUMN IF NOT EXISTS created_at TIMESTAMPTZ;
ALTER TABLE group_follows ALTER COLUMN created_at SET DEFAULT now();

ALTER TABLE researcher_follows ADD COLUMN IF NOT EXISTS created_at TIMESTAMPTZ;
ALTER TABLE researcher_follows ALTER COLUMN created_at SET DEFAULT now();
ALTER TABLE researcher_follows ADD COLUMN IF NOT EXISTS interest_areas TEXT[];
ALTER TABLE researcher_follows ADD COLUMN IF NOT EXISTS interest_embedding vector(1024);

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
  group_id VARCHAR(255) PRIMARY KEY REFERENCES research_group(group_id) ON DELETE CASCADE,
  embedding vector(1024) NOT NULL
);
CREATE TABLE IF NOT EXISTS post_vectors (
  post_id BIGINT PRIMARY KEY REFERENCES posts(id) ON DELETE CASCADE,
  embedding vector(1024) NOT NULL
);

-- Conferências
CREATE TABLE IF NOT EXISTS conferences (
  id BIGINT PRIMARY KEY,
  field VARCHAR(255) NOT NULL,
  short_name VARCHAR(255),
  full_name TEXT,
  submission_date DATE,
  conference_date DATE,
  location TEXT,
  ccf_rank VARCHAR(8),
  detail_page TEXT,
  cp_index_score DOUBLE PRECISION
);
CREATE INDEX IF NOT EXISTS idx_conferences_field_date ON conferences(field, conference_date);
CREATE TABLE IF NOT EXISTS conference_vectors (
  conference_id BIGINT PRIMARY KEY REFERENCES conferences(id) ON DELETE CASCADE,
  embedding vector(1024) NOT NULL
);
CREATE TABLE IF NOT EXISTS conference_field_refresh (
  field VARCHAR(255) PRIMARY KEY,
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
