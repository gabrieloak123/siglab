# SIGLab

O SIGLab é uma rede social de futebol para torcedores e grupos de torcida.

## Linguagem

**Torcedor**

Conta com um perfil de futebol: time do coração (`favorite_team`), times
acompanhados (`followed_teams`) e ligas acompanhadas (`followed_leagues`).

**Grupo de torcedores**

Escopo social de uma comunidade de torcedores. O vínculo entre torcedor e grupo
pode ter os papéis `MEMBER` e `LEADER`.

**Dashboard do grupo**

Visão dos indicadores de um único grupo. No SIGLab Futebol inclui últimos
seguidores do grupo e top tags por curtidas.

**Recomendação social**

Seleção e ordenação personalizadas de sugestões de torcedores, grupos e
publicações no feed. Grupos são sugeridos por embeddings do perfil; pessoas e
posts usam o grafo social.

**Jogo sugerido**

Partida de futebol recuperada da API-Football e ordenada pela similaridade entre
os assuntos do torcedor e os times/ligas do jogo.
