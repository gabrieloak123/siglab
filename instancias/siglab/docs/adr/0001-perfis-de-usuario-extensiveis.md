# ADR 0001 - Perfis de usuário extensíveis por domínio

## Status

Aceita

## Contexto

O SIGLab está evoluindo da Fase 1 para um framework (Fase 2). Hoje a entidade
`User` concentra dados de conta e dados específicos do domínio de pesquisa:

- atributos de pesquisador: `interest_areas`, `authorId`, `orcid`;
- vínculo com grupos de pesquisa: `userResearchGroups`, `getGroups()`;
- regra de domínio no serviço genérico: `UserService.deleteById` impede excluir
  o último líder de um grupo.

A entidade de junção `User_ResearchGroup` também carrega acoplamentos:

- chave composta por `userEmail + groupId`;
- papel específico `isLeader`;
- dependência direta de `ResearchGroup`.

Isso impede reutilizar o núcleo para outros domínios sem carregar o vocabulário
de pesquisa.

## Decisão

Separar o núcleo do framework do domínio de pesquisa.

### Núcleo (`framework.*`)

- `User` passa a representar apenas conta/identidade.
- `UserProfileDefinition` será o ponto de extensão para perfis de usuário.
- `UserProfileRegistry` descobre implementações de `UserProfileDefinition`.
- `UserMembership` e `UserMembershipId` definem o contrato genérico de vínculo
  com um escopo opaco (`scopeId`).

### Domínio de pesquisa (`research.*`)

- `ResearcherProfile` armazena `interest_areas`, `authorId` e `orcid`.
- `ResearchMembership` substitui `User_ResearchGroup`.
- `ResearchMembershipId` usa `userId + groupId`, não `userEmail`.
- `ResearchProfileDefinition` implementa `UserProfileDefinition`.

### Papéis

Papéis são ponto fixo do perfil. O contrato expõe `roles()`,
`hasRole(...)`, `changeRoles(...)` e `countWithRole(...)`. Na primeira
implementação, o banco mantém `is_leader` e o domínio traduz para
`MEMBER`/`LEADER`. A evolução futura pode mover papéis para tabela própria sem
quebrar o contrato.

### Compatibilidade

As representações públicas continuam expondo os campos em seu formato
original pelo DTO do domínio de pesquisa. Nos fluxos de conta, a aplicação
escolhe um perfil padrão e a API recebe e devolve seus atributos no objeto
`profile`. A definição do perfil valida a entrada de conta. Na edição,
atributos omitidos são preservados. Conta e perfil são gravados na mesma
transação.

## Alternativas consideradas

### Entidade JPA genérica para vínculo

Rejeitada. JPA/Hibernate não mapeiam bem `@ManyToOne` para tipo genérico ou
interface, `@OneToMany(mappedBy = ...)` exige entidade concreta e consultas
JPQL perdem tipagem.

### Manter campos de pesquisa em `User`

Rejeitada no médio prazo. Resolveria a curto prazo, mas manteria o núcleo
acoplado ao domínio e dificultaria reutilização.

## Consequências

Positivas:

- O núcleo não depende de `ResearchGroup`.
- Novos domínios podem registrar outro `UserProfileDefinition`.
- Regras de exclusão/saída ficam no perfil do domínio.
- O vínculo usa chave estável (`userId`) em vez de e-mail.

Negativas / custo:

- Migração de banco e atualização de serviços/controllers.
- Necessidade de DTO de compatibilidade enquanto o frontend não muda.
- Mais classes e pacotes.

## Plano de migração

1. Criar contratos `framework.profile`.
2. Criar `ResearcherProfile`, `ResearchMembership` e `ResearchProfileDefinition`.
3. Adaptar serviços para usar `UserProfileRegistry`/`ResearchProfileDefinition`.
4. Manter JSON compatível com `ResearchUserResponse`.
5. Migrar dados de `users` e `user_research_group`.
6. Remover colunas antigas de `users` após validação.

## Notas de implementação

- **Schema estrutural/mockado**: como os dados são mockados, `schema.sql` e `db-init/*` foram alinhados ao estado-alvo declarativo. Migrações condicionais em Java (`ResearchSchemaMigration`) foram removidas para evitar SQL dinâmico/DDL frágil no bootstrap.
- **Chaves estáveis**: `user_research_group` usa PK composta `(user_id, group_id)`; perfis de pesquisa usam `researcher_profile.user_id` como PK/FK para `users`.
- **Mapeamento JPA**: entidades com identificador atribuído (`ResearchMembership`, `ResearcherProfile`) implementam `Persistable` e definem dono gravável das colunas `@MapsId` para evitar duplicação de escrita e falhas de UPDATE no Hibernate.
- **Compatibilidade de API**: `User` permanece conta genérica; respostas de pesquisa usam DTO/assembler compatível com o contrato atual.
- **Autenticação/sessão**: sessão HTTP passou a carregar `userId` para suportar fluxo autenticado após a generalização de `User`.
- **Leitura pública**: listagem/detalhe de posts de grupo foram liberados para visitantes (sneak peek), mantendo mutações e curtidas autenticadas.
