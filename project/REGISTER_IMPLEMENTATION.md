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

## Validação

- `./mvnw clean test`: fontes e testes compilaram; 21 testes reportados, 18 passaram e 3 tiveram erro de inicialização devido à indisponibilidade do Docker (contextLoads e os dois testes de integração).
- Os 18 testes de service/API cobrem normalização anterior à consulta e persistência, BCrypt, LOCAL/ACTIVE, duplicidade prévia e por constraint, validações, JSON inválido, limites de tamanho, resposta pública, Location e erros internos genéricos.
- `./mvnw -Dtest=RegisterUserServiceTests,RegisterApiTests test`: 18 testes passaram, BUILD SUCCESS.
- `git diff --check`: sem problemas de whitespace.

## Pendências e limitações

Os três testes dependentes do PostgreSQL precisam ser executados localmente com Docker disponível usando `./mvnw clean test`. O socket do Docker deste ambiente não permite acesso; portanto, a unicidade no PostgreSQL e a inicialização real do contexto não foram verificadas em execução aqui. Os testes não são ignorados automaticamente quando Docker está indisponível.

## Diff resumido

Adiciona controller → service transacional → repository, DTOs separados, configuração BCrypt, tratamento de erros e testes. Estende apenas a entidade User com uma factory. Nenhuma migration ou outra entidade foi alterada por esta implementação; alterações anteriores no workspace foram preservadas. Não foram adicionados login, JWT ou outros fluxos do MVP.
