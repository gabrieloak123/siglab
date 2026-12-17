# Rede social de livros

## Decisões confirmadas

- A rede de livros é uma segunda aplicação do framework, com configuração e banco próprios.
- Nome e e-mail são dados da conta. O perfil de leitor seleciona livros e autores favoritos do catálogo compartilhado e recebe gêneros favoritos em texto livre.
- A leitura concluída pertence a um grupo escolhido. Cada combinação de leitor, título e grupo conta uma vez.
- O dashboard exibe o total de conclusões no grupo, as conclusões por leitor, as conclusões pelo gênero principal do título e o ranking de títulos pela quantidade de leitores que os concluíram no grupo.
- A busca difusa extrai palavras-chave dos títulos, autores e gêneros favoritos do leitor. Compara essas palavras com os favoritos das pessoas, o nome e a descrição dos grupos e o título e as tags das publicações.
- A primeira versão inclui um catálogo inicial de obras, autores e gêneros principais. Edições da mesma obra compartilham o registro e a posição no ranking.
- O leitor pode remover uma conclusão própria e registrar o livro correto. O dashboard reflete as duas operações.
- A busca difusa normaliza acentos e maiúsculas, tolera pequenos erros de digitação e prioriza correspondências exatas após a normalização.
- Na ausência de favoritos ou correspondências, as listas usam candidatos elegíveis, com pessoas e grupos por atividade recente e publicações por data.
- Membros atuais podem registrar suas próprias conclusões e consultar o dashboard do grupo.
- Quando um leitor sai do grupo, suas conclusões permanecem nos quatro indicadores. O detalhamento por leitor identifica a pessoa como ex-integrante.
- A recomendação ordena primeiro pela quantidade de correspondências exatas e usa as correspondências difusas para desempatar.
- No preenchimento, a atividade de uma pessoa é a data da última publicação de sua autoria. A atividade de um grupo é a data da última publicação visível no grupo. Sem publicações, valem as datas de cadastro da pessoa e de criação do grupo, respectivamente.
