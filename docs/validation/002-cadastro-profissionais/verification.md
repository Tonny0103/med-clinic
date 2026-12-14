# Verificação — cadastro de profissionais

Data: 14/12/2026. Dados usados nos testes: nomes, CPFs e e-mails fictícios.

## Executado

- `mvnw.cmd -B -ntp test` com JDK 26: **34 testes, nenhuma falha**.
- `mvnw.cmd -B -ntp verify` com JDK 26: **aprovado**, incluindo os mesmos 34 testes e empacotamento.
- `mvnw.cmd -B -ntp spotless:check` com JDK 17: **aprovado**, após `spotless:apply` nos arquivos Java da funcionalidade.
- `docker compose -f compose.yaml -f compose.mail-test.yaml config --quiet`: **aprovado**.
- Testes de integração com H2 e MockMvc: criação, CPF/e-mail/CRM únicos, busca por nome normalizado, edição com versão, convite de uso único, login individual, bloqueio de Médico/Secretário na gestão, inativação que encerra sessão, recusa de convite inativo, reativação, preservação de ID e eventos, e ausência de rota de exclusão.
- Renderização da lista e da ficha gerencial verificada por MockMvc.

## Limites observados

- O ambiente tem JDK 17 e 26, sem JDK 21. A versão atual do Palantir Java Format falhou no JDK 26; por isso `verify` e `spotless:check` foram aprovados separadamente com os JDKs acima. O comando combinado `verify spotless:check` não teve resultado aprovado neste ambiente.
- O fluxo por navegador com SMTP real/Mailpit, o cronômetro de cadastro inferior a dois minutos e a interrupção do SMTP não foram executados. O envio e a falha de entrega foram verificados com um adaptador de e-mail controlado nos testes. O Compose de Mailpit foi validado, mas seus serviços não foram iniciados nesta verificação.
- A aplicação foi testada com H2. A migração foi escrita para PostgreSQL, mas não houve execução de integração contra PostgreSQL nesta verificação.

Para repetir a demonstração manual, siga o [roteiro](../../../specs/002-cadastro-profissionais/quickstart.md) com caixas de captura e dados fictícios.
