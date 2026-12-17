# Recomendação social como ponto variável do framework

Cada aplicação configura uma estratégia ativa para sugestões de torcedores,
sugestões de grupos e recomendação de publicações no feed. O framework fornece
consultas de candidatos elegíveis que a estratégia pode combinar com seus
critérios de relevância antes de aplicar os limites independentes de pessoas e
grupos. Isso preserva as regras sociais comuns e permite aplicar filtros,
ordenação e limites na fonte dos dados.

A estratégia pode consultar os dados sociais e, quando mantiver dados próprios,
pode receber notificações de mudanças após a confirmação da transação. Assim,
as notificações refletem mudanças efetivamente salvas.

No SIGLab Futebol, `EmbeddingSocialRecommendation` é a estratégia padrão para
grupos: `groups()` usa os embeddings do perfil do torcedor. `people()` e
`posts()` continuam delegando ao grafo social. A sugestão de jogos também usa
embeddings, mas é um domínio da aplicação de futebol, não do framework.
