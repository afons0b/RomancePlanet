# Etapa 3B — validação de Bearer JWT

O backend existente agora atua como Resource Server. Não foi criado outro projeto ou pacote raiz, nem adicionada funcionalidade de login.

## Arquivos modificados

- `pom.xml`: troca as declarações diretas de JOSE e do starter básico pelo starter oficial de Resource Server.
- `src/main/java/romance/planet/project/config/JwtConfig.java`: adiciona JwtDecoder com chave pública, RS256 exclusivo e validadores de tempo, issuer, audience e UUID do subject. A estrutura de leitura de chaves permanece na mesma classe.
- `src/main/java/romance/planet/project/config/JwtProperties.java`: adiciona clockSkew, validado entre 0 e 60 segundos inteiros.
- `src/main/java/romance/planet/project/config/SecurityConfig.java`: conecta oauth2ResourceServer à cadeia existente e reutiliza os handlers de 401/403.
- `src/main/resources/application.yml`: adiciona `clock-skew: ${JWT_CLOCK_SKEW:30s}`.
- `src/test/java/romance/planet/project/JwtTestSupport.java`: fornece clockSkew nos fixtures e propriedades de teste.
- `src/test/java/romance/planet/project/config/JwtConfigTests.java`: verifica o bean JwtDecoder e limites da configuração de tolerância.
- `src/test/java/romance/planet/project/security/service/AccessTokenServiceTests.java`: ajusta a construção de JwtProperties, preservando os testes de emissão.

## Arquivos criados

- `src/main/java/romance/planet/project/security/validation/JwtSubjectValidator.java`.
- `src/test/java/romance/planet/project/security/validation/JwtSubjectValidatorTests.java`.
- `src/test/java/romance/planet/project/security/BearerJwtIntegrationTests.java`.
- `SECURITY_STAGE_3B.md`.

## Dependências finais

A árvore Maven foi executada e confirmou:

```text
spring-boot-starter-security-oauth2-resource-server:4.1.1
  spring-boot-starter-security:4.1.1
  spring-boot-security-oauth2-resource-server:4.1.1
    spring-security-oauth2-jose:7.1.1
      nimbus-jose-jwt:10.9.1
    spring-security-oauth2-resource-server:7.1.1
spring-security-test:7.1.1 (test)
```

Não há declaração direta redundante do starter básico ou de JOSE. Não foi adicionado Authorization Server nem uma biblioteca JWT paralela.

## Validação e autenticação

NimbusJwtDecoder usa somente a chave pública confiável e aceita exclusivamente RS256. O encoder anterior permanece disponível e continua usando o par de chaves para emissão. Não houve extração de JwtKeyLoader ou JwtRsaKeyPair.

JwtTimestampValidator recebe o Clock existente e exige exp presente. Issuer e audience são conferidos pelos validadores oficiais. JwtSubjectValidator exige subject presente e um UUID completo de 36 caracteres aceito pelo parser, com comparação de formato; letras maiúsculas e minúsculas são aceitas. Valores abreviados, espaços e valores inválidos são rejeitados com mensagem genérica.

O kid não é comparado com a configuração de emissão: um kid diferente é aceito se a assinatura corresponder à chave pública confiável. Uma assinatura feita por outra chave ou um algoritmo diferente são rejeitados.

A configuração usa oauth2ResourceServer e o BearerTokenAuthenticationFilter oficial. Não há filtro próprio, conversor de permissões ou consulta ao banco no processamento do token. O nome da Authentication é o subject. O conversor padrão do Spring Security 7.1.1 preserva FACTOR_BEARER; os tokens emitidos não possuem scope/scp e os testes confirmam ausência de SCOPE_.

## Tolerância de relógio

Padrão: 30 segundos, configurável por JWT_CLOCK_SKEW. São permitidos apenas segundos inteiros no intervalo de 0 a 60. Configuração negativa, acima de 60 segundos ou fracionária impede a inicialização.

Com o Clock fixo nos testes, tokens expirados há 1, 29 e exatamente 30 segundos são aceitos; expirados há 31 e 120 segundos são rejeitados. O Clock fixo torna esses limites determinísticos. Caso nbf esteja presente, ele também recebe a validação temporal padrão do Spring; nbf não é obrigatório.

## Contrato HTTP e sessão

Os handlers existentes são usados tanto pela cadeia geral quanto pelo Resource Server. O contrato application/problem+json permanece com somente status numérico, title e detail textuais. Não há instance, JWT recebido, claims ou detalhes de falhas criptográficas na resposta. Nenhum log de JWT foi adicionado.

401:

```json
{"status":401,"title":"Unauthorized","detail":"Autenticação necessária"}
```

403 permanece:

```json
{"status":403,"title":"Forbidden","detail":"Acesso negado"}
```

POST /api/v1/auth/register continua público sem token. Se o cliente enviar um Bearer inválido, recebe 401 mesmo nessa rota, conforme o comportamento padrão aprovado. A política STATELESS, CSRF/form login/HTTP Basic/request cache desabilitados e o dispatcher ERROR permitido foram preservados.

Não houve mudança no AuthenticationManager de senha nem nos handlers HTTP.

## Testes e resultados

Comando executado: `sg docker -c './mvnw clean test'`. O sg ativa o grupo Docker já atribuído ao usuário no ambiente do agente. PostgreSQL 17 foi iniciado via Testcontainers.

Resultado em 2026-09-15: **Tests run: 124, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS**, em 19,934 segundos.

- Os 88 testes anteriores continuam passando.
- 22 verificações de Bearer HTTP foram adicionadas.
- 8 verificações de subject UUID foram adicionadas.
- 6 verificações de tolerância de relógio foram adicionadas aos testes de configuração.

BearerJwtIntegrationTests usa a cadeia real, JWTs assinados e uma rota exclusiva de src/test. Confirma acesso válido, UUID na Authentication, FACTOR_BEARER sem SCOPE_, ausência de token, adulteração, expiração, exp ausente, outra chave, issuer/audience incorretos, subject ausente/inválido, token malformado, outro kid confiável e algoritmo incompatível. Os erros são comparados com JSON estrito de três campos.

Todas as requisições desses testes verificam ausência de sessão e Set-Cookie. O acesso válido usa UUID sem usuário cadastrado e confirma zero statements SQL preparados pelo Hibernate. Uma requisição posterior sem token retorna 401. Os testes anteriores continuam cobrindo cadastro válido/duplicado e o handler 403.

A árvore final de dependências também terminou com BUILD SUCCESS. `git diff --check` não encontrou problemas de whitespace.

## Limites e situação

Nenhum endpoint de login, DTO de login, refresh token, revogação, persistência de tokens, roles, scopes, autorização por casal, rate limit ou migration foi implementado. Sem consulta por requisição, esta etapa valida o JWT criptograficamente; não faz revogação nem revalidação do status do usuário no banco.

Nenhum commit ou push foi executado. Implementação pronta para revisão; a próxima etapa depende de autorização.
