# RomancePlanet

Projeto Spring Boot com Java 21 e Maven.

Abra `pom.xml` como projeto Maven no IntelliJ e selecione o JDK 21.

No Windows, use `mvnw.cmd` no lugar de `./mvnw`.
O wrapper baixa a versão do Maven automaticamente no primeiro uso.

## Banco de desenvolvimento local

O perfil `local`, configurado em `src/main/resources/application-local.yml`, usa:

- PostgreSQL em `127.0.0.1:5433`;
- banco e usuário `romance_planet`;
- senha pela variável `SPRING_DATASOURCE_PASSWORD`.

### Docker Compose

O `compose.yml` executa PostgreSQL 17 com dados persistidos no volume
`romance-planet-db`. Execute os comandos na raiz do projeto.

Neste ambiente já existe uma senha em `.local/postgresql/password`, fora do Git.
Em uma instalação nova, defina `SPRING_DATASOURCE_PASSWORD` com uma senha local.

```bash
export SPRING_DATASOURCE_PASSWORD="$(cat .local/postgresql/password)"
docker compose up -d --wait
```

O container cria o banco vazio. Ao iniciar o Spring, o Flyway cria as tabelas.
Para abrir o terminal SQL dentro do container:

```bash
docker compose exec postgres psql -U romance_planet -d romance_planet
```

Para parar o container preservando os dados:

```bash
docker compose down
```

A senha é configurada na primeira criação do volume; mudar apenas a variável
de ambiente não altera a senha de um banco existente.

### Troca da instância nativa para Docker

A instância criada inicialmente está em `.local/postgresql/data`, também fora
do Git. Ela usa a mesma porta do Compose e precisa ser parada antes de subir o
container:

```bash
/usr/lib/postgresql/14/bin/pg_ctl -D .local/postgresql/data stop -m fast
```

O volume Docker é um banco separado: os dados da instância nativa não são
transferidos automaticamente. A pasta original permanece preservada. Se já
houver dados de negócio nela, exporte-os e restaure-os antes de usar o novo banco.

Para voltar à instância nativa, pare o container e execute:

```bash
/usr/lib/postgresql/14/bin/pg_ctl -D .local/postgresql/data \
  -l .local/postgresql/server.log \
  -o "-h 127.0.0.1 -p 5433 -k $PWD/.local/postgresql" start
```

### Executar o Spring

Para executar os testes e a aplicação:

```bash
export SPRING_PROFILES_ACTIVE=local
export SPRING_DATASOURCE_PASSWORD="$(cat .local/postgresql/password)"
./mvnw clean test
./mvnw spring-boot:run
```

O Flyway aplica as oito migrations ao iniciar o contexto Spring. O Hibernate
valida a compatibilidade entre as entidades e as tabelas (`ddl-auto: validate`).

Para conectar pelo IntelliJ, use host `127.0.0.1`, porta `5433`, banco e usuário
`romance_planet` e a senha do arquivo local. Para executar a aplicação pela IDE,
configure o perfil `local` e a variável `SPRING_DATASOURCE_PASSWORD`.

Em outro ambiente, provisione um PostgreSQL e configure
`SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` e
`SPRING_DATASOURCE_PASSWORD`, sem ativar o perfil `local`.
