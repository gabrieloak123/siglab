# Recomendação social como ponto variável do framework

Cada aplicação configura uma estratégia ativa para sugestões de pessoas, sugestões de grupos e recomendação de publicações no feed. O motor do framework recebe os candidatos elegíveis e as pontuações por critério por meio de contratos Java. A aplicação configura a operação que combina essas pontuações. O motor ordena os candidatos e aplica o desempate, o preenchimento e os limites da lista depois da combinação. As consultas que conhecem o esquema de armazenamento ficam no adaptador da aplicação.

A estratégia pode consultar os dados sociais e, quando mantiver dados próprios, pode receber notificações de mudanças após a confirmação da transação. Assim, as notificações refletem mudanças efetivamente salvas. A recomendação de conferências pertence ao SIGLab.

## Configuração e entrega

A aplicação define uma política independente para pessoas, grupos e publicações. Cada critério tem um nome em inglês. A política combina as contribuições em Java e distingue uma pontuação zero da ausência de pontuação. Cada lista pode configurar o desempate entre pontuados e a ordem de preenchimento.

A estratégia recebe notificações locais após o commit de mudanças sociais. As notificações não são persistidas para reenvio. A estratégia por grafos consulta o estado salvo diretamente. O SIGLab mantém vetores de perfil e conferência necessários à recomendação de conferências e gera palavras-chave de publicações sem produzir vetores sociais.

O feed retorna páginas de 20 publicações. O cursor registra a pontuação, a data e o ID da última publicação entregue e é validado para o usuário e o modo. O motor percorre os candidatos em lotes a cada requisição e retém até 21 para detectar a próxima página. A ordem de pontuação, data e ID é exata para dados estáveis. O frontend suprime duplicatas e permite reiniciar a leitura quando o grafo muda.
