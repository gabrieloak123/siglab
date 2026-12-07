-- =====================================================================
-- DADOS DE DEMONSTRACAO (estado-alvo estrutural)
--
-- Roda na criação do banco (db-init), após init.sql.
-- Senha de TODOS os usuarios: teste123
-- =====================================================================

BEGIN;

-- Limpa dados existentes (ordem segura para FKs do estado-alvo).
TRUNCATE TABLE
    indexing_jobs,
    conference_vectors, conference_field_refresh, conferences,
    post_vectors, user_vectors, group_vectors, user_discovery_vectors, user_like_vectors,
    researcher_follows, group_follows, post_likes,
    posts, kanban_tasks, kanban_columns, group_invites,
    user_research_group, researcher_profile,
    research_group, users
RESTART IDENTITY CASCADE;

-- 1. users (conta genérica)
INSERT INTO users (name, email, password, verification_level) VALUES
('Ana Inteligência', 'ana.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Bruno Robótica', 'bruno.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Carla Dados', 'carla.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Diego Visão', 'diego.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Elisa Saúde', 'elisa.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Felipe Bio', 'felipe.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Gabriela Médica', 'gabriela.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Henrique Clínico', 'henrique.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Isabela Ambiente', 'isabela.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('João Energia', 'joao.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Karen Clima', 'karen.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Lucas Oceano', 'lucas.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Marina Educação', 'marina.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Nicolas Ensino', 'nicolas.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Olívia Inclusão', 'olivia.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Paulo Jogos', 'paulo.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Renata Redes', 'renata.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Sérgio Segurança', 'sergio.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Talita Nuvem', 'talita.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO'),
('Vitor IoT', 'vitor.teste@siglab.local', '$2y$10$D7DB0PrPd.LlyFBkm.u1WO0MgnXyv6CNdDK2TWELResi4C4pTz/ka', 'NAO_VERIFICADO');

-- 2. researcher_profile (extensão de pesquisa)
INSERT INTO researcher_profile (user_id, interest_areas, author_id, orcid) VALUES
(1, ARRAY['Inteligência Artificial','Aprendizado de Máquina','Visão Computacional'], NULL, NULL),
(2, ARRAY['Robótica','Inteligência Artificial','Sistemas Autônomos'], NULL, NULL),
(3, ARRAY['Ciência de Dados','Aprendizado de Máquina','Mineração de Dados'], NULL, NULL),
(4, ARRAY['Visão Computacional','Processamento de Imagens','Inteligência Artificial'], NULL, NULL),
(5, ARRAY['Informática em Saúde','Bioinformática','Diagnóstico Assistido'], NULL, NULL),
(6, ARRAY['Bioinformática','Genômica','Saúde Digital'], NULL, NULL),
(7, ARRAY['Imagens Médicas','Diagnóstico Assistido','Saúde Digital'], NULL, NULL),
(8, ARRAY['Dados Clínicos','Informática em Saúde','Epidemiologia'], NULL, NULL),
(9, ARRAY['Mudanças Climáticas','Sensoriamento Remoto','Sustentabilidade'], NULL, NULL),
(10, ARRAY['Energia Renovável','Sustentabilidade','Otimização'], NULL, NULL),
(11, ARRAY['Climatologia','Modelagem Ambiental','Mudanças Climáticas'], NULL, NULL),
(12, ARRAY['Oceanografia','Conservação','Sensoriamento Remoto'], NULL, NULL),
(13, ARRAY['Tecnologia Educacional','Aprendizagem','Educação a Distância'], NULL, NULL),
(14, ARRAY['Metodologias Ativas','Formação Docente','Avaliação'], NULL, NULL),
(15, ARRAY['Educação Inclusiva','Acessibilidade','Tecnologia Assistiva'], NULL, NULL),
(16, ARRAY['Jogos Educacionais','Gamificação','Aprendizagem'], NULL, NULL),
(17, ARRAY['Redes de Computadores','Segurança','Sistemas Distribuídos'], NULL, NULL),
(18, ARRAY['Cibersegurança','Criptografia','Privacidade'], NULL, NULL),
(19, ARRAY['Computação em Nuvem','Sistemas Distribuídos','DevOps'], NULL, NULL),
(20, ARRAY['Internet das Coisas','Redes de Sensores','Sistemas Embarcados'], NULL, NULL);

-- 3. research_group
INSERT INTO research_group (group_id, name, research_fields) VALUES
('lab-ia', 'Laboratório de Inteligência Artificial', ARRAY['Inteligência Artificial','Aprendizado de Máquina','Visão Computacional']),
('lab-saude', 'Laboratório de Saúde Digital', ARRAY['Informática em Saúde','Bioinformática','Diagnóstico Assistido']),
('lab-ambiente', 'Laboratório de Sustentabilidade', ARRAY['Mudanças Climáticas','Sensoriamento Remoto','Sustentabilidade']),
('lab-educacao', 'Laboratório de Educação e Tecnologia', ARRAY['Tecnologia Educacional','Aprendizagem','Educação Inclusiva']),
('lab-redes', 'Laboratório de Redes e Segurança', ARRAY['Redes de Computadores','Cibersegurança','Sistemas Distribuídos']);

-- 4. user_research_group (estado alvo: user_id + group_id)
INSERT INTO user_research_group (user_id, group_id, is_leader) VALUES
(1,'lab-ia',true), (2,'lab-ia',false),
(5,'lab-saude',true), (6,'lab-saude',false),
(9,'lab-ambiente',true), (10,'lab-ambiente',false),
(13,'lab-educacao',true), (14,'lab-educacao',false),
(17,'lab-redes',true), (18,'lab-redes',false);

-- 5. posts
INSERT INTO posts (group_id, publisher_user_id, title, description, content, tags, post_type, keywords, created_at) VALUES
('lab-ia',1,'Detecção de objetos em tempo real','Novo método para detectar objetos em imagens com baixa latência.','Resumo experimental do artigo de visão computacional.',ARRAY['IA','visão'],'ARTIGO',ARRAY['visão computacional','detecção de objetos','aprendizado profundo'],now()-interval '1 day'),
('lab-ia',2,'Robôs móveis em ambientes dinâmicos','Planejamento seguro de trajetórias para robôs autônomos.','Resultados de navegação e controle.',ARRAY['robótica'],'ARTIGO',ARRAY['robótica','planejamento','sistemas autônomos'],now()-interval '2 days'),
('lab-saude',5,'IA no diagnóstico por imagem','Classificação de exames médicos com apoio computacional.','Estudo aplicado a imagens médicas.',ARRAY['saúde','IA'],'ARTIGO',ARRAY['imagens médicas','diagnóstico assistido','saúde digital'],now()-interval '3 days'),
('lab-saude',6,'Genômica para medicina personalizada','Análise de variantes genéticas para apoio clínico.','Pesquisa em bioinformática e genômica.',ARRAY['bioinformática'],'ARTIGO',ARRAY['genômica','bioinformática','medicina personalizada'],now()-interval '4 days'),
('lab-ambiente',9,'Monitoramento climático por satélite','Uso de sensoriamento remoto para acompanhar mudanças climáticas.','Resumo de dados ambientais orbitais.',ARRAY['clima'],'ARTIGO',ARRAY['mudanças climáticas','sensoriamento remoto','sustentabilidade'],now()-interval '5 days'),
('lab-ambiente',10,'Otimização de energia solar','Modelo para melhorar a geração de energia renovável.','Análise de eficiência energética.',ARRAY['energia'],'ARTIGO',ARRAY['energia renovável','otimização','sustentabilidade'],now()-interval '6 days'),
('lab-educacao',13,'Plataformas adaptativas de aprendizagem','Ambientes educacionais adaptados ao perfil do estudante.','Tecnologia aplicada ao ensino.',ARRAY['educação'],'ARTIGO',ARRAY['tecnologia educacional','aprendizagem','personalização'],now()-interval '7 days'),
('lab-educacao',14,'Metodologias ativas no ensino superior','Avaliação de aprendizagem baseada em projetos.','Relato de prática docente.',ARRAY['ensino'],'ARTIGO',ARRAY['metodologias ativas','avaliação','formação docente'],now()-interval '8 days'),
('lab-redes',17,'Detecção de intrusão em redes','Análise distribuída de tráfego para detectar ataques.','Experimentos de segurança em redes.',ARRAY['segurança'],'ARTIGO',ARRAY['cibersegurança','redes de computadores','detecção de intrusão'],now()-interval '9 days'),
('lab-redes',18,'Privacidade em sistemas distribuídos','Protocolo criptográfico para serviços em nuvem.','Resumo sobre privacidade e criptografia.',ARRAY['privacidade'],'ARTIGO',ARRAY['criptografia','privacidade','sistemas distribuídos'],now()-interval '10 days');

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
FROM research_group g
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
INSERT INTO researcher_follows(follower_id, followed_id, created_at) VALUES
(1,2,now()-interval '20 days'),(1,5,now()-interval '19 days'),(5,6,now()-interval '18 days'),
(9,10,now()-interval '17 days'),(13,14,now()-interval '16 days'),(17,18,now()-interval '15 days'),
(2,3,now()-interval '14 days'),(6,7,now()-interval '13 days'),(10,11,now()-interval '12 days'),
(14,15,now()-interval '11 days');
INSERT INTO group_follows(follower_id, group_id, created_at) VALUES
(1,'lab-ia',now()-interval '20 days'),(1,'lab-saude',now()-interval '19 days'),
(5,'lab-saude',now()-interval '18 days'),(9,'lab-ambiente',now()-interval '17 days'),
(13,'lab-educacao',now()-interval '16 days'),(17,'lab-redes',now()-interval '15 days');

COMMIT;
