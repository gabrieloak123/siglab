# ADR 0001 - Perfis de usuário extensíveis por domínio

## Status

Aceita; vocabulário atualizado para o domínio de futebol.

## Contexto

O SIGLab está evoluindo da Fase 1 para um framework (Fase 2). Na implementação
original, a entidade `User` concentrava dados de conta e dados específicos do
domínio da aplicação:

- atributos específicos do domínio da aplicação;
- vínculo com grupos na própria entidade de conta;
- regra de domínio no serviço genérico: `UserService.deleteById` impede excluir
  o último líder de um grupo.

A entidade de junção antiga também carregava acoplamentos:

- chave composta por `userEmail + groupId`;
- papel específico `isLeader`;
- dependência direta da entidade concreta de grupo.

Isso impedia reutilizar o núcleo para outros domínios sem carregar vocabulário
que não pertence ao framework.

## Decisão

Separar o núcleo do framework da implementação concreta de futebol.

### Núcleo (`framework.*`)

- `User` passa a representar apenas conta/identidade.
- `UserProfileDefinition` é o ponto de extensão para perfis de usuário.
- `UserProfileRegistry` descobre implementações de `UserProfileDefinition`.
- `UserMembership` e `UserMembershipId` definem o contrato genérico de vínculo
  com um escopo opaco (`scopeId`).

### Domínio de futebol (`fan.*`)

- `FanProfile` armazena `favorite_team`, `followed_teams` e `followed_leagues`.
- `FanMembership` substitui a junção antiga do domínio anterior.
- `FanMembershipId` usa `userId + groupId`, não `userEmail`.
- `FanProfileDefinition` implementa `UserProfileDefinition` com a chave `fan`.

### Papéis

Papéis são ponto fixo do perfil. O contrato expõe `roles()`,
`hasRole(...)`, `changeRoles(...)` e `countWithRole(...)`. No banco mantemos
`is_leader` e o domínio traduz para `MEMBER`/`LEADER`. Uma evolução futura pode
mover papéis para tabela própria sem quebrar o contrato.

### Compatibilidade

A API expõe o perfil por `FanUserResponse`/`FanUserViewAssembler`, mantendo os
dados de conta (`id`, `nome`, `e-mail`) fora da entidade `User` quando pertencem
ao domínio. `verification_level` e `institutional_domain` permanecem na conta
por serem atributos de identidade institucional.

## Alternativas consideradas

### Entidade JPA genérica para vínculo

Rejeitada. JPA/Hibernate não mapeiam bem `@ManyToOne` para tipo genérico ou
interface, `@OneToMany(mappedBy = ...)` exige entidade concreta e consultas
JPQL perdem tipagem.

### Manter campos do domínio em `User`

Rejeitada no médio prazo. Resolveria a curto prazo, mas manteria o núcleo
acoplado ao domínio e dificultaria reutilização.

## Consequências

Positivas:

- O núcleo não depende de `FanGroup`.
- Novos domínios podem registrar outro `UserProfileDefinition`.
- Regras de exclusão/saída ficam no perfil do domínio.
- O vínculo usa chave estável (`userId`) em vez de e-mail.

Negativas / custo:

- Migração de banco e atualização de serviços/controllers.
- Necessidade de DTO de compatibilidade enquanto o frontend não muda.
- Mais classes e pacotes.

## Plano de migração

1. Criar contratos `framework.profile`.
2. Criar `FanProfile`, `FanMembership` e `FanProfileDefinition`.
3. Adaptar serviços para usar `UserProfileRegistry`/`FanProfileDefinition`.
4. Expor o perfil de futebol em `FanUserResponse`.
5. Migrar dados para `fan_profile` e `user_fan_group`.
6. Remover colunas antigas de `users` após validação.

## Notas de implementação

- **Schema estrutural/mockado**: `schema.sql` e `db-init/*` foram alinhados ao
  estado-alvo declarativo para evitar DDL dinâmico no bootstrap.
- **Chaves estáveis**: `user_fan_group` usa PK composta `(user_id, group_id)`, e
  `fan_profile.user_id` é PK/FK para `users`.
- **Mapeamento JPA**: entidades com identificador atribuído (`FanMembership`,
  `FanProfile`) implementam `Persistable` e definem dono gravável das colunas
  `@MapsId` para evitar duplicação de escrita e falhas de UPDATE no Hibernate.
- **Compatibilidade de API**: `User` permanece conta genérica; respostas de
  futebol usam DTO/assembler próprio.
- **Autenticação/sessão**: sessão HTTP passou a carregar `userId` para suportar
  o fluxo autenticado após a generalização de `User`.
- **Leitura pública**: listagem/detalhe de posts de grupo foram liberados para
  visitantes, mantendo mutações e curtidas autenticadas.
