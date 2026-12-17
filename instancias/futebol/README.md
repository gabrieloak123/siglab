# SIGLab

## TL;DR

Para subir os serviços:

```bash
docker compose up --build
```

Execute o Compose a partir deste diretório. Defina no ambiente
`POSTGRES_DB`, `POSTGRES_USER` e `POSTGRES_PASSWORD` antes de subir os serviços.


## Build da aplicação

Com JDK 25, execute `mvn -pl :soccer-app -am -DskipTests package` na raiz do repositório. O reator
empacota `social-framework` e compila o app de futebol com o mesmo artefato.
Para selecionar o app com suas dependências:

```bash
mvn -pl :soccer-app -am -DskipTests package
```

O JAR executável fica em `soccer-app/target/soccer-app-0.0.1-SNAPSHOT.jar`.
O núcleo reutilizável fica em `social-framework/`; as particularidades de
futebol (perfil do torcedor, jogos e recomendações) ficam em `soccer-app/`.

A estratégia padrão de recomendação é `embedding`. Para instalar outra
estratégia, forneça um bean `SocialRecommendation` e selecione outro valor em
`app.recommendation.strategy`. Isso desativa a estratégia vetorial e sua fila.

## Rede e recomendações

Configure no ambiente `CLOUDFLARE_ACCOUNT_ID`,
`CLOUDFLARE_API_TOKEN`, `GEMINI_API_KEY` e `GOOGLE_CLIENT_ID`. O cadastro pede
um time do coração e, opcionalmente, times e ligas acompanhados. O SIGLab usa
esses tópicos para gerar vetores de 1024 dimensões com o modelo
[bge-m3](https://developers.cloudflare.com/workers-ai/models/bge-m3/) no
PostgreSQL com pgvector. A fila de perfis é processada em segundo plano.

O painel sugere até três torcedores e três grupos. As sugestões de grupos vêm
dos embeddings; pessoas e posts no feed usam o grafo social. Seguir um torcedor
por assuntos específicos filtra quais times e ligas entram no feed e nos avisos
por e-mail. Visitantes sem login podem ver grupos e posts, mas não interagir.

A tela inicial também sugere jogos. As partidas vêm da API-Football v3 e são
ordenadas pela similaridade entre o perfil do torcedor e os assuntos do jogo.
Configure `SOCCER_API_KEY`; no plano Free, use `SOCCER_FIXTURE_FROM`,
`SOCCER_FIXTURE_TO` e `SOCCER_FIXTURE_SEASON` para escolher uma janela disponível
(por padrão, uma semana em 2023).

O botão de entrada com Google usa
[Google Identity](https://developers.google.com/identity/gsi/web/guides/verify-google-id-token).
No primeiro acesso, nome e e-mail são preenchidos pela identidade Google e o
torcedor confirma seu perfil. O selo `INSTITUCIONAL` usa exclusivamente o claim
confiável `hd` do Google Workspace; o domínio textual do e-mail não é usado como
prova. Quem já possui uma conta com senha pode vinculá-la ao Google em
Gerenciar Perfil; o e-mail da credencial Google precisa coincidir com o da
conta.

Se já existir volume PostgreSQL antigo, o `schema.sql` do `soccer-app` aplica as
novas tabelas e colunas na inicialização, mas a imagem do serviço de banco deve
ser `pgvector/pgvector:pg16` para disponibilizar a extensão.

Para resetar:

```bash
docker compose down -v
```

### Dados de demonstração

Os dados de demonstração (20 usuários, 5 grupos e 10 posts de teste) são
carregados automaticamente na criação do banco: a pasta `db-init` é montada em
`/docker-entrypoint-initdb.d`, e o `db-init/mock1.sql` roda depois do
`db-init/init.sql`. Para recriá-los em um banco que já está em uso:

```bash
docker compose exec -T db psql -v ON_ERROR_STOP=1 -U siglab -d siglab < db-init/mock1.sql
```

Todos os usuários de demonstração usam a senha `teste123`. O script também cria
seguimentos que alimentam a recomendação social. A fila identifica os perfis
sem vetor e gera os embeddings usados pelas sugestões de grupos e jogos.

Falhas na indexação de perfis são repetidas com espera progressiva até cinco
tentativas. Após corrigir a causa, reenfileire os trabalhos de perfil:

```bash
docker compose exec -T db psql -U siglab -d siglab -c "UPDATE indexing_jobs SET status='PENDING', attempts=0, available_at=now(), lease_until=NULL, version=version+1 WHERE entity_type='USER' AND status='ERROR';"
```

Os limites de conexão e leitura dos clientes HTTP externos podem ser configurados
em milissegundos com `EXTERNAL_CONNECT_TIMEOUT_MS` e `EXTERNAL_READ_TIMEOUT_MS`
(padrões: 5000 e 20000). O serviço precisa ser reiniciado após alterar o `.env`.

## Front

No diretório `frontend`:

```bash
npm install
npm run dev
```

Abra [http://localhost:3001](http://localhost:3001). As chamadas para
`/backend-api` são proxyadas para o serviço `backend` do Compose.

## Back

### Reference Documentation

* [Official Apache Maven documentation](https://maven.apache.org/guides/index.html)
* [Spring Boot Maven Plugin Reference Guide](https://docs.spring.io/spring-boot/4.1.1/maven-plugin)
* [Create an OCI image](https://docs.spring.io/spring-boot/4.1.1/maven-plugin/build-image.html)
* [Spring Web](https://docs.spring.io/spring-boot/4.1.1/reference/web/servlet.html)
* [Validation](https://docs.spring.io/spring-boot/4.1.1/reference/io/validation.html)
* [Spring Security](https://docs.spring.io/spring-boot/4.1.1/reference/web/spring-security.html)
* [OAuth2 Resource Server](https://docs.spring.io/spring-boot/4.1.1/reference/web/spring-security.html#web.security.oauth2.server)
* [Spring Data JPA](https://docs.spring.io/spring-boot/4.1.1/reference/data/sql.html#data.sql.jpa-and-spring-data)
* [Spring Boot DevTools](https://docs.spring.io/spring-boot/4.1.1/reference/using/devtools.html)
