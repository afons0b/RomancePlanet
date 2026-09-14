# Autenticação — etapa 2B: validação de credenciais

Etapa concluída, limitada à configuração e validação da autenticação por senha com componentes padrão do Spring Security.

## Arquivos criados

- `src/main/java/romance/planet/project/config/AuthenticationConfig.java`
- `src/test/java/romance/planet/project/security/AuthenticationIntegrationTests.java`
- `SECURITY_STAGE_2B.md`

Nenhum arquivo existente foi modificado.

## Configuração

AuthenticationConfig declara um DaoAuthenticationProvider construído com LocalUserDetailsService e configurado com o PasswordEncoder BCrypt existente. A comparação da senha é realizada pelo provider usando esse encoder, sem comparação manual no serviço e sem provider personalizado.

O bean AuthenticationManager é um ProviderManager que utiliza esse único provider. Ele está disponível para injeção pelo futuro serviço de login.

SecurityConfig não precisou de alteração: não foi adicionado um filtro que receba credenciais nesta etapa. O bean não cria, por si só, um endpoint de autenticação. A cadeia existente continua com cadastro público por POST, demais rotas protegidas e política STATELESS. Os testes anteriores com a cadeia real continuam passando, incluindo ausência de sessão HTTP.

As APIs foram conferidas nos JARs do Spring Security 7.1.1. Foram preservados os valores padrão hideUserNotFoundExceptions=true e eraseCredentialsAfterAuthentication=true, também confirmados em teste.

## Comportamentos verificados

- Uma senha correta autentica um usuário LOCAL e ACTIVE, inclusive com e-mail contendo espaços externos e letras maiúsculas.
- Senha incorreta e usuário inexistente produzem BadCredentialsException com a mesma mensagem genérica.
- Usuários GOOGLE e APPLE não autenticam por senha, mesmo quando os fixtures possuem um hash BCrypt correspondente à senha fornecida. A falha também é BadCredentialsException, com a mesma mensagem de usuário inexistente.
- BLOCKED produz LockedException; DELETED produz DisabledException, conforme os indicadores do principal e o comportamento padrão do Spring.
- Após sucesso, Authentication.getCredentials() é nulo. O principal continua sendo LocalUserPrincipal, conserva UUID/e-mail e apresenta getPassword() nulo.
- O hash armazenado no PostgreSQL permanece inalterado. Um novo carregamento continua obtendo o hash e uma segunda autenticação do mesmo usuário também funciona, retornando outro principal com suas credenciais apagadas.
- Os testes não exigem uma lista exata de authorities na autenticação retornada.

O apagamento automático do ProviderManager se aplica ao resultado autenticado e ao principal que implementa CredentialsContainer. O token de entrada é responsabilidade do chamador; o helper de teste o limpa em finally, inclusive em falhas. Não há armazenamento de credenciais em sessão.

As exceções desta etapa permanecem internas. Não foram alterados handlers HTTP nem criado tratamento HTTP de falhas de login.

## Testes executados

Comando: `sg docker -c './mvnw clean test'`. O sg apenas ativa o grupo Docker já atribuído ao usuário no ambiente do agente. PostgreSQL 17 foi iniciado via Testcontainers.

Resultado final em 2026-09-14: **Tests run: 63, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS**, em 16,271 segundos.

- AuthenticationIntegrationTests: 7 passaram.
- LocalUserDetailsServiceTests: 14 passaram.
- LocalUserDetailsServiceIntegrationTests: 6 passaram.
- LocalUserPrincipalTests: 5 passaram.
- SecurityIntegrationTests: 10 passaram.
- RegisterApiTests: 15 passaram.
- RegisterUserServiceTests: 3 passaram.
- RegisterIntegrationTests: 2 passaram.
- ProjectApplicationTests: 1 passou.

Todos os 56 testes anteriores foram executados e passaram, além das 7 verificações novas. Os fixtures usam senhas descartáveis geradas em memória e hashes produzidos pelo encoder configurado. Os dados dos testes novos são revertidos ao final de cada transação.

`git diff --check`: sem problemas de whitespace.

## Diff resumido e limites

Adiciona dois beans de autenticação em uma classe de configuração, testes de integração e este relatório. Não altera cadastro, principal, serviço de carregamento, handlers, políticas HTTP, dependências ou migrations.

Não foram implementados endpoint/controller/DTO de login, JWT, refresh token, rate limit, logout, roles ou permissões. Nenhum commit ou push foi executado. A próxima etapa depende de nova autorização.
