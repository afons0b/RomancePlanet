# Cadastro local de usuário

Implementado `POST /api/v1/auth/register`, limitado ao cadastro local.

## Arquivos modificados

- `pom.xml`: adiciona somente `spring-security-crypto` para BCrypt e `testcontainers-postgresql` com escopo de teste.
- `src/main/java/romance/planet/project/domain/user/User.java`: adiciona a factory `registerLocal`, com validação de argumentos e estado LOCAL/ACTIVE, sem setters públicos. A factory atribui UUID e timestamps UTC com `Instant`, mantendo o construtor JPA protegido e as anotações de timestamps do Hibernate.
- `src/test/java/romance/planet/project/ProjectApplicationTests.java`: preserva `contextLoads`, herdando a configuração do PostgreSQL de teste.

## Arquivos criados

Sob `src/main/java/romance/planet/project/`:

- `repository/UserRepository.java`
- `auth/controller/AuthController.java`
- `auth/service/RegisterUserService.java`
- `auth/exception/EmailAlreadyRegisteredException.java`
- `auth/exception/InvalidRegistrationException.java`
- `auth/dto/RegisterRequest.java`
- `auth/dto/RegisterResponse.java`
- `config/PasswordEncoderConfig.java`
- `api/error/ApiExceptionHandler.java`
- `api/error/ApiProblemDetail.java`

Sob `src/test/`:

- `java/romance/planet/project/PostgresTestSupport.java`
- `java/romance/planet/project/auth/service/RegisterUserServiceTests.java`
- `java/romance/planet/project/auth/controller/RegisterApiTests.java`
- `java/romance/planet/project/auth/RegisterIntegrationTests.java`
- `resources/mockito-extensions/org.mockito.plugins.MockMaker`

Também criado este relatório, `REGISTER_IMPLEMENTATION.md`.

## Decisões

- Bean Validation valida o DTO de entrada. O DTO remove espaços externos do e-mail para permitir a validação de formato; o service também remove espaços externos e aplica minúsculas com `Locale.ROOT` antes da consulta e persistência.
- O service comprime sequências de espaços do nome e valida novamente seu comprimento após normalização.
- Senhas não são normalizadas. Além de 8–72 caracteres, são limitadas a 72 bytes UTF-8, limite do BCrypt, retornando 400 quando excedido. Isso restringe senhas multibyte que ultrapassem esse limite mesmo com até 72 caracteres.
- A factory recebe somente o hash BCrypt. UUID e timestamps UTC são atribuídos pela factory; o Hibernate mantém os timestamps na persistência.
- O service transacional usa `saveAndFlush`. A pré-consulta retorna um conflito amigável; a constraint PostgreSQL continua sendo a garantia final.
- O tratamento centralizado reconhece a constraint `uq_users_email` e SQLSTATE `23505` na cadeia da exceção Hibernate. Somente essa violação de integridade é convertida em 409.
- Erros usam `ProblemDetail`; JSON inválido e campos inválidos retornam 400, duplicidade retorna 409 e erros inesperados retornam 500 genérico. Respostas não contêm SQL, constraints ou valores rejeitados.
- O DTO de saída possui apenas id, displayName, email, status e createdAt. O retorno é 201 com Location `/api/v1/users/{id}`. Essa referência não adiciona um endpoint de consulta nesta etapa.
- Testcontainers usa `postgres:17`, banco isolado e migrations existentes. O teste de unicidade persiste diretamente duas entidades com o mesmo e-mail, sem pré-consulta e sem paralelismo.
- Mockito usa mocks por subclasses, evitando a dependência de instrumentação dinâmica para os mocks destes testes.

## Validação final — 2026-09-11

- Após a remoção de `instance`, a suíte completa foi executada com `sg docker -c './mvnw clean test'`: **Tests run: 21, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS** (12,751 s). O grupo Docker já atribuído ao usuário precisou ser ativado no shell do agente. Foram executados 15 testes de API, 3 de service, 2 de integração com PostgreSQL 17 e 1 de inicialização do contexto.
- A primeira tentativa neste ambiente terminou com BUILD FAILURE (18 passaram, 3 erros por falta de acesso ao Docker). Esse bloqueio foi resolvido antes da execução final acima.
- Teste HTTP real: POST em `http://localhost:8090/api/v1/auth/register`, com nome válido, senha descartável gerada em memória e e-mail `email-invalido`, retornou **400**. Corpo: `{"status":400,"detail":"Campos inválidos","title":"Bad Request","errors":{"email":"deve ser um endereço de e-mail bem formado"}}`. A resposta foi verificada quanto à ausência de instance, senha, hash, stack trace e SQL.
- Configuração local do IntelliJ `ProjectApplication`: **SERVER_PORT=8090**. O arquivo principal mantém `port: ${SERVER_PORT:8080}` e não foi alterado.
- Consulta direta ao PostgreSQL do Compose: último usuário por created_at, id `057d3959-e7c0-48df-a667-7d2fbbdda8cb`, nome `afonso`, e-mail `ana.teste.8096@examplecom`. Nome e e-mail passaram nas verificações SQL de normalização. Provedor LOCAL, auth_subject nulo, status ACTIVE.
- O campo password_hash contém BCrypt, com prefixo `$2a$10$` e tamanho 60. Não foi impresso o hash completo. A tabela não possui coluna de senha original; os testes também confirmam que a senha persistida não é texto puro e corresponde ao hash BCrypt. A senha original desse registro não foi consultada nem fornecida ao agente.
- Timestamps desse registro, em UTC: created_at `2026-09-11 19:55:39.761806`; updated_at `2026-09-11 19:55:39.761819`.
- O usuário já confirmou manualmente cadastro válido com 201/Location, resposta pública e duplicidade com 409. Validações de campos e omissão de instance também estão cobertas pelos testes automatizados.
- `git diff --check`: sem problemas de whitespace. Diff pendente restrito ao relatório, ApiExceptionHandler, ApiProblemDetail e RegisterApiTests. Arquivos locais da IDE ficam fora do commit.

## Situação

Validação final do cadastro concluída. Nenhuma funcionalidade adicional foi implementada. Nenhuma senha real foi incluída no relatório ou no novo diff.

## Diff resumido

Adiciona controller → service transacional → repository, DTOs separados, configuração BCrypt, tratamento de erros e testes. Estende apenas a entidade User com uma factory. Nenhuma migration ou outra entidade foi alterada por esta implementação; alterações anteriores no workspace foram preservadas. Não foram adicionados login, JWT ou outros fluxos do MVP.
