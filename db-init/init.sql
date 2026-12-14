-- 1. Tabela de Usuários (conta genérica)
CREATE TABLE IF NOT EXISTS users (
    id BIGSERIAL PRIMARY KEY,
    email VARCHAR(255) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    name VARCHAR(255) NOT NULL,
    google_subject VARCHAR(255) UNIQUE,
    verification_level VARCHAR(30) NOT NULL DEFAULT 'NAO_VERIFICADO',
    institutional_domain VARCHAR(255)
);

-- 2. Perfil de torcedor (extensão de domínio)
CREATE TABLE IF NOT EXISTS fan_profile (
    user_id BIGINT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    favorite_team VARCHAR(255) NOT NULL,
    followed_teams TEXT[],
    followed_leagues TEXT[]
);

-- 3. Tabela de Grupos de Torcedores (fan_group)
CREATE TABLE IF NOT EXISTS fan_group (
    group_id VARCHAR(255) PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    topics TEXT[]
);

-- 4. Tabela de Junção (user_fan_group) - estado alvo
CREATE TABLE IF NOT EXISTS user_fan_group (
    user_id BIGINT NOT NULL,
    group_id VARCHAR(255) NOT NULL,
    is_leader BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (user_id, group_id),
    CONSTRAINT fk_user_fan_group_user
        FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_user_fan_group_group
        FOREIGN KEY (group_id) REFERENCES fan_group (group_id) ON DELETE CASCADE ON UPDATE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_user_fan_group_user_id ON user_fan_group(user_id);
CREATE INDEX IF NOT EXISTS idx_user_fan_group_group_id ON user_fan_group(group_id);


-- 7. Posts do grupo
CREATE TABLE IF NOT EXISTS posts (
    id BIGSERIAL PRIMARY KEY,
    group_id VARCHAR(255) NOT NULL,
    publisher_user_id BIGINT,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    content TEXT,
    tags TEXT[],
    post_type VARCHAR(20),
    keywords TEXT[],
    file_path VARCHAR(500),
    created_at TIMESTAMP NOT NULL DEFAULT now(),
    CONSTRAINT fk_posts_publisher
        FOREIGN KEY (publisher_user_id) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT fk_posts_fan_group
        FOREIGN KEY (group_id) REFERENCES fan_group (group_id) ON DELETE CASCADE ON UPDATE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_posts_group ON posts (group_id);

-- 8. Extensões e tabelas auxiliares usadas pelo backend
CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE IF NOT EXISTS user_follows (
    follower_id BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    followed_id BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    followed_teams TEXT[],
    followed_leagues TEXT[],
    follow_embedding vector(1024),
    created_at TIMESTAMPTZ DEFAULT now(),
    PRIMARY KEY (follower_id, followed_id),
    CONSTRAINT ck_no_self_follow CHECK (follower_id <> followed_id)
);

CREATE TABLE IF NOT EXISTS group_follows (
    follower_id BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    group_id VARCHAR(255) NOT NULL REFERENCES fan_group (group_id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ DEFAULT now(),
    PRIMARY KEY (follower_id, group_id)
);

CREATE TABLE IF NOT EXISTS post_likes (
    user_id BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    post_id BIGINT NOT NULL REFERENCES posts (id) ON DELETE CASCADE,
    created_at TIMESTAMP NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, post_id)
);

CREATE TABLE IF NOT EXISTS user_vectors (
    user_id BIGINT PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    embedding vector(1024) NOT NULL
);
CREATE TABLE IF NOT EXISTS group_vectors (
    group_id VARCHAR(255) PRIMARY KEY REFERENCES fan_group (group_id) ON DELETE CASCADE,
    embedding vector(1024) NOT NULL
);
CREATE TABLE IF NOT EXISTS post_vectors (
    post_id BIGINT PRIMARY KEY REFERENCES posts (id) ON DELETE CASCADE,
    embedding vector(1024) NOT NULL
);

-- Jogos (API-Football v3 /fixtures) - substitui conferências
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
-- refresh por assunto (time ou liga) para respeitar cota da API
CREATE TABLE IF NOT EXISTS match_subject_refresh (
    subject VARCHAR(255) PRIMARY KEY,
    refreshed_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS user_discovery_vectors (
    user_id BIGINT PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    embedding vector(1024) NOT NULL
);
CREATE TABLE IF NOT EXISTS user_like_vectors (
    user_id BIGINT PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    embedding vector(1024) NOT NULL
);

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

CREATE TABLE IF NOT EXISTS group_invites (
    token VARCHAR(255) PRIMARY KEY,
    created_at TIMESTAMP NOT NULL,
    created_by_email VARCHAR(255) NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    group_id VARCHAR(255) NOT NULL,
    used BOOLEAN NOT NULL
);
