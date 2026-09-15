# JWT access token — etapa 3A

Infraestrutura de emissão concluída. Nenhum endpoint de login, Resource Server ou filtro de Bearer foi implementado.

## Arquivos criados

- `src/main/java/romance/planet/project/config/JwtProperties.java`: propriedades e validações de issuer, audience, keyId, duração e recursos das chaves.
- `src/main/java/romance/planet/project/config/JwtConfig.java`: leitura e validação RSA, JwtEncoder RS256 e Clock UTC.
- `src/main/java/romance/planet/project/security/service/AccessTokenService.java`: emissão usando somente UUID, configuração e Clock.
- `src/main/java/romance/planet/project/security/token/IssuedAccessToken.java`: resultado com token e Instant expiresAt; toString omite o token.
- `src/test/java/romance/planet/project/JwtTestSupport.java`: gera RSA temporário, grava PEMs fora do projeto, registra propriedades via DynamicPropertySource e agenda limpeza na saída normal da JVM.
- `src/test/java/romance/planet/project/config/JwtConfigTests.java`: inicialização válida e rejeição de configurações/chaves inválidas.
- `src/test/java/romance/planet/project/security/service/AccessTokenServiceTests.java`: assinatura, cabeçalho, claims, duração, adulteração, outra chave e representação textual.
- `SECURITY_STAGE_3A.md`: este relatório e instruções locais.

## Arquivos modificados

- `pom.xml`: adiciona somente spring-security-oauth2-jose, com versão 7.1.1 gerenciada pelo Spring Boot. Nimbus é dependência transitiva do suporte oficial; não foi adicionada uma biblioteca JWT paralela.
- `src/main/resources/application.yml`: propriedades security.jwt e referências externas para as chaves. Porta e datasource preservados.
- `src/test/java/romance/planet/project/PostgresTestSupport.java`: passa a estender JwtTestSupport, sem incorporar código de chaves à infraestrutura PostgreSQL.

Foram conferidos todos os cinco testes com @SpringBootTest: ProjectApplicationTests, RegisterIntegrationTests, SecurityIntegrationTests, LocalUserDetailsServiceIntegrationTests e AuthenticationIntegrationTests. Todos herdam de PostgresTestSupport e recebem as propriedades JWT por essa hierarquia.

## Configuração e validação

Valores padrão não secretos:

- JWT_ISSUER: romance-planet.
- JWT_AUDIENCE: romance-planet-api.
- JWT_ACCESS_TOKEN_TTL: 15m.
- JWT_KEY_ID: romance-planet-local.

JWT_PUBLIC_KEY_PATH e JWT_PRIVATE_KEY_PATH são obrigatórios e apontam para recursos PEM externos, usando file: seguido de caminho absoluto.

Na inicialização, a aplicação lê as chaves, exige RSA de pelo menos 2048 bits, privada PKCS#8 e pública X.509 SubjectPublicKeyInfo, e verifica o par por assinatura/verificação de um desafio interno. Arquivos ausentes, ilegíveis, formatos inválidos, chaves pequenas ou pares incompatíveis impedem a inicialização. As mensagens não incluem conteúdo das chaves nem propagam as causas de parsing criptográfico.

Issuer, audience e keyId precisam ter conteúdo. A duração precisa ser estritamente positiva e usar segundos inteiros: a serialização JWT utilizada representa os timestamps com essa precisão. Isso evita retornar expiresAt com frações que não existam no exp assinado. O Clock de produção usa UTC, e iat é truncado para segundos.

JwtEncoder é construído pela API NimbusJwtEncoder.withKeyPair(publicKey, privateKey), fixando RS256 e o kid configurado. Não há JwtDecoder como bean de produção.

## Emissão

AccessTokenService.issue(UUID) retorna IssuedAccessToken. O serviço não consulta o banco nem autentica credenciais; o futuro fluxo de login deverá chamá-lo somente após autenticar o usuário.

Cabeçalho emitido: alg=RS256, typ=JWT e kid configurado.

O payload contém exclusivamente:

- sub: UUID recebido, como string.
- iss: issuer configurado.
- aud: lista contendo a audiência configurada.
- iat: instante obtido do Clock, em segundos.
- exp: iat mais a duração configurada.
- jti: novo UUID a cada emissão.

Não são incluídos nome, e-mail, status, provedor, senha, hash, roles ou authorities. Não foram adicionados logs de tokens. IssuedAccessToken.toString() mostra somente a expiração.

## Desenvolvimento local

Na pasta project, para gerar um par local novo de RSA 3072 bits, execute uma única vez:

```bash
umask 077
mkdir -p .local
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:3072 -out .local/jwt-private.pem
openssl pkey -in .local/jwt-private.pem -pubout -out .local/jwt-public.pem
chmod 600 .local/jwt-private.pem
```

A pasta .local/ já está ignorada pelo Git. Não sobrescreva um par existente se quiser continuar usando a mesma chave.

No mesmo terminal, configure os caminhos:

```bash
export JWT_PRIVATE_KEY_PATH="file:$PWD/.local/jwt-private.pem"
export JWT_PUBLIC_KEY_PATH="file:$PWD/.local/jwt-public.pem"
```

Opcionalmente sobrescreva os metadados não secretos:

```bash
export JWT_ISSUER=romance-planet
export JWT_AUDIENCE=romance-planet-api
export JWT_ACCESS_TOKEN_TTL=15m
export JWT_KEY_ID=romance-planet-local
```

Para executar pelo IntelliJ, cadastre JWT_PRIVATE_KEY_PATH e JWT_PUBLIC_KEY_PATH na configuração de execução, com os mesmos caminhos absolutos e prefixo file:. Preserve a variável da senha do PostgreSQL e SERVER_PORT, se usados. As variáveis de um terminal não são automaticamente adicionadas ao Run do IntelliJ.

A aplicação agora exige os caminhos de ambas as chaves para iniciar. Nenhuma chave de desenvolvimento foi gerada ou adicionada ao repositório durante esta entrega.

## Testes e produção

Os testes geram um par RSA 2048 bits independente em diretório temporário do sistema, sem depender de .local ou de variáveis reais. Arquivos privados recebem permissão 600 onde POSIX está disponível. Arquivos compartilhados são removidos via deleteOnExit na saída normal da JVM; fixtures específicos usam @TempDir. Encerramento abrupto pode impedir a limpeza normal.

Em produção, provisione o par por gerenciamento de segredos e monte os PEMs com acesso restrito. Configure seus caminhos externos e, quando necessário, issuer, audience, duração e keyId. As instâncias emissoras devem usar o par provisionado; não há geração automática de chaves em produção. O kid identifica a chave, mas rotação operacional e publicação de chaves não fazem parte desta etapa.

## Validação executada

Comando: `sg docker -c './mvnw clean test'`. O sg ativa o grupo Docker já atribuído ao usuário no ambiente do agente. Testcontainers iniciou PostgreSQL 17.

Resultado final em 2026-09-14: **Tests run: 88, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS**, em 16,442 segundos.

- 63 testes anteriores passaram.
- JwtConfigTests: 18 verificações passaram.
- AccessTokenServiceTests: 7 verificações passaram.

Assinaturas são verificadas com NimbusJwtDecoder criado exclusivamente nos testes e limitado a RS256. O validador temporal é desativado nesse decoder de teste porque o Clock de emissão é fixo; iat, exp e expiresAt são comparados explicitamente. A rejeição operacional de Bearer expirado permanece reservada à etapa 3B.

Os testes confirmam assinatura válida, alg/typ/kid, conjunto exato das seis claims, valores configuráveis, duração, UUID do subject, jti distinto, falha após adulteração e com outra chave pública, omissão do token em toString e falhas de inicialização. Nenhum PEM real ou token foi adicionado a arquivos versionados.

`git diff --check`: sem problemas de whitespace.

## Escopo preservado

SecurityConfig, AuthenticationConfig, LocalUserPrincipal, cadastro, handlers HTTP e migrations permaneceram intactos. Não foram implementados login, DTO/controller de login, validação de Bearer, filtros JWT, refresh token, logout, roles, cookies ou rate limit. Não houve commit nem push. A próxima etapa depende de nova autorização.
