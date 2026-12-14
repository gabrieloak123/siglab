-- =====================================================================
-- DADOS DE DEMONSTRACAO (rede social de futebol)
--
-- Roda na criação do banco (db-init), após init.sql.
-- Senha de TODOS os usuarios: teste123
-- =====================================================================

BEGIN;

-- Limpa dados existentes (ordem segura para FKs do estado-alvo).
TRUNCATE TABLE
    indexing_jobs,
    match_vectors, match_subject_refresh, matches,
    post_vectors, user_vectors, group_vectors, user_discovery_vectors, user_like_vectors,
    user_follows, group_follows, post_likes,
    posts, group_invites,
    user_fan_group, fan_profile,
    fan_group, users
RESTART IDENTITY CASCADE;

-- 1. users (conta genérica)
INSERT INTO users (name, email, password, verification_level) VALUES
('Ana Flamengo', 'ana.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Bruno Palmeiras', 'bruno.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Carla Corinthians', 'carla.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Diego São Paulo', 'diego.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Elisa Santos', 'elisa.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Felipe Grêmio', 'felipe.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Gabriela Inter', 'gabriela.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Henrique Cruzeiro', 'henrique.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Isabela Atlético-MG', 'isabela.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('João Botafogo', 'joao.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Karen Vasco', 'karen.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Lucas Fluminense', 'lucas.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Marina Real Madrid', 'marina.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Nicolas Barcelona', 'nicolas.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Olívia Manchester City', 'olivia.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Paulo Arsenal', 'paulo.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Renata PSG', 'renata.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Sérgio Bayern', 'sergio.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Talita Milan', 'talita.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Vitor Benfica', 'vitor.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO');

-- 2. fan_profile (extensão de torcedor)
INSERT INTO fan_profile (user_id, favorite_team, followed_teams, followed_leagues) VALUES
(1,  'Flamengo',         ARRAY['Flamengo','Real Madrid'],          ARRAY['Brasileirão Série A','Libertadores']),
(2,  'Palmeiras',        ARRAY['Palmeiras','Manchester City'],     ARRAY['Brasileirão Série A','Copa do Brasil']),
(3,  'Corinthians',      ARRAY['Corinthians','Milan'],             ARRAY['Brasileirão Série A','Paulistão']),
(4,  'São Paulo',        ARRAY['São Paulo','Barcelona'],           ARRAY['Brasileirão Série A','Libertadores']),
(5,  'Santos',           ARRAY['Santos','Flamengo'],               ARRAY['Brasileirão Série B','Paulistão']),
(6,  'Grêmio',           ARRAY['Grêmio','Internacional'],          ARRAY['Brasileirão Série A','Libertadores']),
(7,  'Internacional',    ARRAY['Internacional','Grêmio'],          ARRAY['Brasileirão Série A','Gauchão']),
(8,  'Cruzeiro',         ARRAY['Cruzeiro','Atlético-MG'],          ARRAY['Brasileirão Série A','Copa do Brasil']),
(9,  'Atlético-MG',      ARRAY['Atlético-MG','Botafogo'],          ARRAY['Brasileirão Série A','Libertadores']),
(10, 'Botafogo',         ARRAY['Botafogo','Fluminense'],           ARRAY['Brasileirão Série A','Libertadores']),
(11, 'Vasco',            ARRAY['Vasco','Flamengo'],                ARRAY['Brasileirão Série A','Carioca']),
(12, 'Fluminense',       ARRAY['Fluminense','Botafogo'],           ARRAY['Brasileirão Série A','Carioca']),
(13, 'Real Madrid',      ARRAY['Real Madrid','Benfica'],           ARRAY['La Liga','Champions League']),
(14, 'Barcelona',        ARRAY['Barcelona','Arsenal'],             ARRAY['La Liga','Champions League']),
(15, 'Manchester City',  ARRAY['Manchester City','Bayern de Munique'], ARRAY['Premier League','Champions League']),
(16, 'Arsenal',          ARRAY['Arsenal','Barcelona'],             ARRAY['Premier League','Champions League']),
(17, 'Paris Saint-Germain', ARRAY['PSG','Milan'],                  ARRAY['Ligue 1','Champions League']),
(18, 'Bayern de Munique', ARRAY['Bayern de Munique','Real Madrid'], ARRAY['Bundesliga','Champions League']),
(19, 'Milan',            ARRAY['Milan','PSG'],                     ARRAY['Serie A','Champions League']),
(20, 'Benfica',          ARRAY['Benfica','Real Madrid'],           ARRAY['Liga Portugal','Champions League']);

-- 3. fan_group
INSERT INTO fan_group (group_id, name, topics) VALUES
('grp-brasileirao', 'Resenha do Brasileirão', ARRAY['Brasileirão Série A','Copa do Brasil','Futebol brasileiro']),
('grp-liberta', 'Libertadores da Depressão', ARRAY['Libertadores','Sul-Americana','Futebol sul-americano']),
('grp-champions', 'Champions League Brasil', ARRAY['Champions League','Premier League','La Liga']),
('grp-europa', 'Futebol Europeu', ARRAY['La Liga','Serie A','Bundesliga','Ligue 1']),
('grp-cartola', 'Cartola e Estatísticas', ARRAY['Brasileirão Série A','Fantasy','Estatísticas de futebol']);

-- 4. user_fan_group (estado alvo: user_id + group_id)
INSERT INTO user_fan_group (user_id, group_id, is_leader) VALUES
(1,'grp-brasileirao',true), (2,'grp-brasileirao',false),
(5,'grp-liberta',true), (6,'grp-liberta',false),
(9,'grp-champions',true), (10,'grp-champions',false),
(13,'grp-europa',true), (14,'grp-europa',false),
(17,'grp-cartola',true), (18,'grp-cartola',false);

-- 5. posts
INSERT INTO posts (group_id, publisher_user_id, title, description, content, tags, post_type, keywords, created_at) VALUES
('grp-brasileirao',1,'Análise: Flamengo no Brasileiro','Pontos fortes do elenco na temporada.','O time tem mantido intensidade alta e bom aproveitamento em casa.',ARRAY['flamengo','brasileirao'],'ANALISE',ARRAY['Flamengo','Brasileirão Série A','tática'],now()-interval '1 day'),
('grp-brasileirao',2,'Palmeiras e o jogo posicional','Como o time controla o meio-campo.','Discussão sobre saída de bola e pressão pós-perda.',ARRAY['palmeiras'],'ANALISE',ARRAY['Palmeiras','Brasileirão Série A','posse de bola'],now()-interval '2 days'),
('grp-liberta',5,'Santos na busca pelo acesso','Campanha na Série B e desafios.','Análise dos últimos jogos e chances de classificação.',ARRAY['santos','serie-b'],'NOTICIA',ARRAY['Santos','Brasileirão Série B','acesso'],now()-interval '3 days'),
('grp-liberta',6,'Grêmio copeiro na Libertadores','Histórico recente em mata-mata.','Comparação entre campanhas e elenco atual.',ARRAY['gremio','libertadores'],'ANALISE',ARRAY['Grêmio','Libertadores','mata-mata'],now()-interval '4 days'),
('grp-champions',9,'Atlético-MG e a intensidade','Pressão alta como marca do time.','Dados de desarmes e transições ofensivas.',ARRAY['galo'],'ANALISE',ARRAY['Atlético-MG','Brasileirão Série A','pressão alta'],now()-interval '5 days'),
('grp-champions',10,'Botafogo na temporada','Regularidade e elenco.','Avaliação do desempenho por competição.',ARRAY['botafogo'],'NOTICIA',ARRAY['Botafogo','Brasileirão Série A','temporada'],now()-interval '6 days'),
('grp-europa',13,'Real Madrid na Champions','Como o time chega para o mata-mata.','Análise de elenco e momentos decisivos.',ARRAY['real-madrid','champions'],'ANALISE',ARRAY['Real Madrid','Champions League','La Liga'],now()-interval '7 days'),
('grp-europa',14,'Barcelona e os jovens da base','Aposta em talentos da La Masia.','Impacto dos jovens no time titular.',ARRAY['barcelona'],'NOTICIA',ARRAY['Barcelona','La Liga','base'],now()-interval '8 days'),
('grp-cartola',17,'Estatísticas para o Cartola','Quem pontua mais em desarmes e finalizações.','Levantamento por posição para a rodada.',ARRAY['cartola','estatisticas'],'DICA',ARRAY['Brasileirão Série A','Fantasy','estatísticas de futebol'],now()-interval '9 days'),
('grp-cartola',18,'Bayern e o domínio na Bundesliga','Números da campanha.','Comparação ofensiva com outras ligas.',ARRAY['bayern','bundesliga'],'ANALISE',ARRAY['Bayern de Munique','Bundesliga','estatísticas de futebol'],now()-interval '10 days');

-- 5.1 Vetores mockados de 1024 dimensões (sem chamada a serviço externo).
INSERT INTO user_vectors (user_id, embedding)
SELECT u.id,
       ('[' || array_to_string(
           array_agg(
             CASE WHEN (u.id * 31 + n) % 7 = 0 THEN 0.9
                  WHEN (u.id * 17 + n) % 5 = 0 THEN 0.6
                  ELSE 0.1 END
             ORDER BY n), ',') || ']')::vector
FROM users u
CROSS JOIN generate_series(1, 1024) n
GROUP BY u.id;

INSERT INTO group_vectors (group_id, embedding)
SELECT g.group_id,
       ('[' || array_to_string(
           array_agg(
             CASE WHEN (length(g.group_id) + n) % 5 = 0 THEN 0.9 ELSE 0.1 END
             ORDER BY n), ',') || ']')::vector
FROM fan_group g
CROSS JOIN generate_series(1, 1024) n
GROUP BY g.group_id;

INSERT INTO post_vectors (post_id, embedding)
SELECT p.id,
       ('[' || array_to_string(
           array_agg(
             CASE WHEN (p.id + n) % 11 = 0 THEN 0.8 ELSE 0.2 END
             ORDER BY n), ',') || ']')::vector
FROM posts p
CROSS JOIN generate_series(1, 1024) n
GROUP BY p.id;

-- 6. seguimentos
INSERT INTO user_follows(follower_id, followed_id, followed_teams, followed_leagues, created_at) VALUES
(1,2,ARRAY['Palmeiras'],ARRAY['Brasileirão Série A'],now()-interval '20 days'),
(1,5,ARRAY['Santos'],ARRAY['Brasileirão Série B'],now()-interval '19 days'),
(5,6,ARRAY['Grêmio'],ARRAY['Libertadores'],now()-interval '18 days'),
(9,10,ARRAY['Botafogo'],ARRAY['Brasileirão Série A'],now()-interval '17 days'),
(13,14,ARRAY['Barcelona'],ARRAY['La Liga'],now()-interval '16 days'),
(17,18,ARRAY['Bayern de Munique'],ARRAY['Bundesliga'],now()-interval '15 days'),
(2,3,ARRAY['Corinthians'],ARRAY['Brasileirão Série A'],now()-interval '14 days'),
(6,7,ARRAY['Internacional'],ARRAY['Gauchão'],now()-interval '13 days'),
(10,11,ARRAY['Vasco'],ARRAY['Carioca'],now()-interval '12 days'),
(14,15,ARRAY['Manchester City'],ARRAY['Premier League'],now()-interval '11 days');

INSERT INTO group_follows(follower_id, group_id, created_at) VALUES
(1,'grp-brasileirao',now()-interval '20 days'),(1,'grp-liberta',now()-interval '19 days'),
(5,'grp-liberta',now()-interval '18 days'),(9,'grp-champions',now()-interval '17 days'),
(13,'grp-europa',now()-interval '16 days'),(17,'grp-cartola',now()-interval '15 days');

-- 7. jogos (exemplo; integração real virá da API-Football v3)
INSERT INTO matches (id, league_name, league_season, home_team, away_team, match_date, venue, status, round, home_goals, away_goals) VALUES
(1001,'Brasileirão Série A',2026,'Flamengo','Palmeiras',now()+interval '2 days','Maracanã','NS','Rodada 10',NULL,NULL),
(1002,'Brasileirão Série A',2026,'Corinthians','São Paulo',now()+interval '3 days','Neo Química Arena','NS','Rodada 10',NULL,NULL),
(1003,'Libertadores',2026,'Grêmio','Fluminense',now()+interval '5 days','Arena do Grêmio','NS','Oitavas de final',NULL,NULL),
(1004,'Champions League',2025,'Real Madrid','Manchester City',now()+interval '7 days','Santiago Bernabéu','NS','Quartas de final',NULL,NULL);

COMMIT;
