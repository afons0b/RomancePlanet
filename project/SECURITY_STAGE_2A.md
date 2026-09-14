# Autenticação — etapa 2A: carregamento do usuário local

Entrega limitada ao carregamento por e-mail e à representação do usuário para o Spring Security. Carregar um principal não autentica uma requisição e não compara senhas.

## Arquivos criados

- `src/main/java/romance/planet/project/security/principal/LocalUserPrincipal.java`
- `src/main/java/romance/planet/project/security/service/LocalUserDetailsService.java`
- `src/test/java/romance/planet/project/security/principal/LocalUserPrincipalTests.java`
- `src/test/java/romance/planet/project/security/service/LocalUserDetailsServiceTests.java`
- `src/test/java/romance/planet/project/security/LocalUserDetailsServiceIntegrationTests.java`
- `SECURITY_STAGE_2A.md`

## Arquivos modificados

- `src/main/java/romance/planet/project/repository/UserRepository.java`: adiciona `Optional<User> findByEmail(String email)`.
- `src/main/resources/application.yml`: remove apenas a exclusão temporária de UserDetailsServiceAutoConfiguration.
- `src/test/java/romance/planet/project/security/SecurityIntegrationTests.java`: substitui a verificação de ausência de UserDetailsService pela confirmação de um único bean, do tipo LocalUserDetailsService.

## Decisões

LocalUserDetailsService implementa UserDetailsService e usa uma transação somente leitura. Valida e-mail nulo ou vazio antes da consulta. Normaliza com trim() e toLowerCase(Locale.ROOT); o teste usa temporariamente o locale turco para comprovar independência do locale do sistema e restaura o valor ao terminar.

Entradas sem e-mail, usuário inexistente e provedor GOOGLE ou APPLE produzem UsernameNotFoundException com a mesma mensagem: “Não foi possível autenticar o usuário”. A exceção não inclui e-mail, provedor, hash ou causa interna. Como proteção adicional, usuários LOCAL sem hash preenchido são rejeitados com a mesma falha. Nenhuma nova resposta HTTP foi criada; o contrato de erros existente foi preservado.

LocalUserPrincipal é uma classe final que implementa UserDetails e CredentialsContainer. Copia UUID, e-mail, hash e indicadores de estado, sem referência à entidade JPA. getUsername() retorna o e-mail. Authorities ficam vazias.

Mapeamento de status:

| Status | isEnabled | isAccountNonLocked |
|---|---|---|
| ACTIVE | true | true |
| BLOCKED | true | false |
| DELETED | false | true |

isAccountNonExpired() e isCredentialsNonExpired() retornam true, pois ainda não há regras de expiração no domínio. BLOCKED e DELETED são carregados com indicadores restritivos para verificação pela futura autenticação; não são tratados como usuários autenticados por este serviço.

getPassword() tem @JsonIgnore diretamente no getter. O hash também é transient, ficando fora da serialização Java padrão. eraseCredentials() atribui null ao hash da instância e pode ser chamado repetidamente. Não altera o usuário persistido. equals() e hashCode() usam somente o UUID; toString() inclui somente UUID e e-mail. Identidade, igualdade e hashCode permanecem estáveis após apagar credenciais.

A exclusão temporária foi removida porque o bean LocalUserDetailsService faz a autoconfiguração do usuário em memória recuar. O teste confirma exatamente um UserDetailsService, do tipo local. Não foi declarado ou implementado AuthenticationManager ou DaoAuthenticationProvider; a infraestrutura interna do Spring continua sendo gerenciada pelo framework.

## Validação

Comando executado: `sg docker -c './mvnw clean test'`. O sg ativa o grupo Docker já atribuído ao usuário no ambiente do agente. Testcontainers usou a imagem postgres:17; o log confirmou PostgreSQL 17.11.

Resultado: **Tests run: 56, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS**, em 15,563 segundos, em 2026-09-14.

- LocalUserPrincipalTests: 5 passaram.
- LocalUserDetailsServiceTests: 14 passaram.
- LocalUserDetailsServiceIntegrationTests: 6 passaram.
- SecurityIntegrationTests: 10 passaram.
- RegisterApiTests: 15 passaram.
- RegisterUserServiceTests: 3 passaram.
- RegisterIntegrationTests: 2 passaram.
- ProjectApplicationTests: 1 passou.

As 31 verificações anteriores continuam passando, com atualização da expectativa sobre o bean UserDetailsService. Foram adicionadas 25 verificações. Os testes cobrem normalização, entradas ausentes, usuário inexistente, provedores incompatíveis, todos os status, omissão de credenciais no JSON usando inclusive o ObjectMapper do Spring, identidade estável e apagamento das credenciais sem alterar o banco. Os fixtures da etapa 2A usam um valor sintético no formato de hash, sem senha real e sem comparação de senha. Os dados de integração são preparados exclusivamente no teste e revertidos ao terminar cada transação.

`git diff --check`: sem problemas de whitespace.

## Escopo preservado

Cadastro, entidade User, SecurityConfig, handlers de erro, migrations e dependências não foram alterados. POST /api/v1/auth/register continua público e as demais rotas permanecem protegidas, conforme os testes com a cadeia real de segurança. A porta padrão continua `${SERVER_PORT:8080}`.

Não foram implementados login, comparação de senha, configuração de AuthenticationManager ou DaoAuthenticationProvider, JWT, refresh token, rate limit, roles ou permissões. Não houve commit ou push. A etapa 2B depende de nova autorização.
