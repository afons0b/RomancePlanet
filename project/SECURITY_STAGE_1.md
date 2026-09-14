# Spring Security — etapa 1

## Entrega

Configuração básica de segurança e erros 401/403 padronizados. Nenhum mecanismo de autenticação por credenciais ou token foi implementado.

## Arquivos criados

- `src/main/java/romance/planet/project/config/SecurityConfig.java`: define a cadeia real de filtros e as regras de acesso.
- `src/main/java/romance/planet/project/security/handler/SecurityProblemWriter.java`: escreve ApiProblemDetail usando o ObjectMapper configurado pelo Spring (Jackson 3), status HTTP e application/problem+json.
- `src/main/java/romance/planet/project/security/handler/ApiAuthenticationEntryPoint.java`: responde 401 com mensagem pública estável quando a cadeia exige autenticação.
- `src/main/java/romance/planet/project/security/handler/ApiAccessDeniedHandler.java`: responde 403 para acesso negado a um principal autenticado; não inclui a mensagem da exceção.
- `src/test/java/romance/planet/project/security/SecurityIntegrationTests.java`: dez verificações, com a cadeia real e uma rota auxiliar exclusiva dos testes; inclui teste isolado do handler 403 com principal autenticado.
- `SECURITY_STAGE_1.md`: este relatório.

## Arquivos modificados

- `pom.xml`: adiciona spring-boot-starter-security e spring-security-test (test), removendo a declaração direta de spring-security-crypto. BCrypt continua disponível transitivamente e PasswordEncoderConfig permanece intacto.
- `src/main/resources/application.yml`: exclui temporariamente somente a autoconfiguração do usuário padrão em memória. Mantém datasource e porta padrão `${SERVER_PORT:8080}`.
- `src/test/java/romance/planet/project/auth/RegisterIntegrationTests.java`: aplica springSecurity() ao MockMvc e verifica que o cadastro bem-sucedido não cria sessão.

## Configuração explicada

1. DispatcherType.ERROR é permitido para o tratamento interno de erros. Uma requisição comum a /error continua protegida.
2. Somente POST /api/v1/auth/register é público. Outras requisições exigem autenticação, inclusive GET nesse mesmo caminho.
3. STATELESS evita o uso de sessão para manter autenticação. Request cache está desativado para não guardar requisições em sessão.
4. CSRF, form login e HTTP Basic estão desativados. Os demais padrões do Spring Security, como headers de segurança e tratamento de usuário anônimo, foram preservados.
5. A cadeia seleciona o AuthenticationEntryPoint para requisições sem autenticação válida; o AccessDeniedHandler é o tratamento para acesso negado com autenticação. Não foram adicionadas regras por perfil na produção.
6. ApiProblemDetail é compartilhado pelo MVC e pela segurança; nenhuma segunda estrutura de erro foi criada. O ObjectMapper é injetado pelo Spring, sem new ObjectMapper ou concatenação manual de JSON.

## Exclusão temporária e compatibilidade

O projeto usa Spring Boot 4.1.1. Nessa versão, o equivalente à classe antiga org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration é:

`org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration`

A classe foi conferida no JAR instalado e na API oficial: https://docs.spring.io/spring-boot/api/java/org/springframework/boot/security/autoconfigure/package-summary.html

Somente essa autoconfiguração foi excluída. SecurityAutoConfiguration permanece ativa. Na etapa 2, remover a exclusão quando for fornecido o UserDetailsService do PostgreSQL. O teste verifica que não existe UserDetailsService automático nesta entrega.

## Erros

Ambos usam Content-Type: application/problem+json e reutilizam ApiProblemDetail. Campos públicos: status numérico, title e detail textuais, conforme o contrato atual. Instance é omitido. Mensagens de exceções, SQL, credenciais e tokens não são serializados.

401:

```json
{"status":401,"title":"Unauthorized","detail":"Autenticação necessária"}
```

403:

```json
{"status":403,"title":"Forbidden","detail":"Acesso negado"}
```

A ordem das propriedades não faz parte do contrato.

## Testes

Comando executado: `sg docker -c './mvnw clean test'`. O sg ativa o grupo Docker já atribuído ao usuário no ambiente do agente.

Resultado final: **Tests run: 31, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS**, em 14,978 segundos.

- RegisterApiTests: 15 passaram.
- RegisterUserServiceTests: 3 passaram.
- RegisterIntegrationTests: 2 passaram, agora com filtros reais.
- ProjectApplicationTests: 1 passou.
- SecurityIntegrationTests: 10 passaram.

Cobertura nova: proteção de rota de teste, /error comum, GET do cadastro e /login; contrato 401 e ausência de instance; ausência de sessão e Set-Cookie; cadastro inválido alcança o MVC sem autenticação e retorna 400; principal de teste autenticado acessa a rota sem persistir autenticação para a próxima requisição; dispatcher ERROR permitido; Basic não habilitado; 403 padronizado com principal autenticado; ausência do usuário automático.

A criação válida com 201 e a duplicidade com 409 são verificadas pelo teste de cadastro com a cadeia real. O teste de constraint única executa contra PostgreSQL 17 via Testcontainers.

`git diff --check`: sem problemas de whitespace.

## Diff resumido e etapa seguinte

Adiciona cadeia de filtros e três componentes pequenos de erro; altera dependências e exclusão temporária; integra segurança aos testes e adiciona cobertura. AuthController, PasswordEncoderConfig, ApiExceptionHandler, ApiProblemDetail, entidades e migrations não foram alterados.

Etapa 2 reservada: carregamento do usuário do PostgreSQL, validação das credenciais e remoção da exclusão temporária. Nada dessa etapa foi implementado. Não foram adicionados JWT, login, refresh token, endpoint de logout, CORS, rate limit, AdminConfig ou autorização por casal. Nenhum commit ou push foi executado nesta entrega.
