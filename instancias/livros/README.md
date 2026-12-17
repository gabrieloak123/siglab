# Rede social de livros

A API implementa contas de leitores e recomendações de pessoas, grupos e
publicações. As rotas principais são `/api/account` e `/api/recommendations`.

Configure `BOOKS_DATABASE_PASSWORD` no ambiente e suba o backend e o
PostgreSQL a partir deste diretório.

```sh
docker compose up
```

A API fica em `http://localhost:8081`.

Para trabalhar com um PostgreSQL externo, configure `BOOKS_DATABASE_URL`,
`BOOKS_DATABASE_USER` e `BOOKS_DATABASE_PASSWORD`. A partir da raiz do
repositório, com JDK 25 e Maven, execute:

```sh
mvn -pl :books-app -am package
java -jar instancias/livros/books-app/target/books-app-0.0.1-SNAPSHOT.jar
```
