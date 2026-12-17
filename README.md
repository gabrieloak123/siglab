# Framework de rede social

Os três backends usam a mesma dependência Maven, [social-framework](social-framework),
que fornece os pontos de extensão de perfil, recomendações e métricas de grupos.

| Instância | Diretório | Serviços locais com Docker Compose |
| --- | --- | --- |
| Futebol | [instancias/futebol](instancias/futebol) | Frontend `3001`, API `8082`, PostgreSQL `5434` |
| Livros | [instancias/livros](instancias/livros) | API `8081` |
| SIGLab | [instancias/siglab](instancias/siglab) | Frontend `3000`, API `8080`, PostgreSQL `5433` |

Para executar uma instância, configure as variáveis de ambiente descritas no
diretório dela e execute `docker compose up` nesse diretório.

Com JDK 25 e Maven, execute `mvn verify` na raiz para compilar e testar o
framework e os três backends. Em Livros, o teste de integração com PostgreSQL
requer também `BOOKS_DATABASE_URL` e as credenciais do banco de teste.

Os testes de integração de Futebol e SIGLab precisam de PostgreSQL com
pgvector. Configure `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`
e `SPRING_DATASOURCE_PASSWORD` para o banco de teste de cada instância.
Execute `mvn -pl :soccer-app -am verify` para Futebol e
`mvn -pl :siglab -am verify` para SIGLab.
