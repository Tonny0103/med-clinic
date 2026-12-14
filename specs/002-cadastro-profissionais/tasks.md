# Tarefas: Cadastro de profissionais

**Entrada**: [plano](plan.md), [especificação](spec.md), [pesquisa](research.md), [modelo](data-model.md), [contratos](contracts/web.md) e [roteiro](quickstart.md).

**Verificação**: Poucos testes essenciais, escritos antes das regras críticas e com falha observada antes da implementação. Usar profissionais fictícios. Fazer um commit por tarefa concluída; marcar `[X]` somente depois da execução. Não registrar como feita uma validação manual que não ocorreu.

**Formato**: `- [ ] Tnnn [P] [USn] ação e caminho`. `[P]` indica trabalho em arquivos distintos sem dependência de outra tarefa ainda aberta; `[USn]` liga a tarefa à história.

## Fase 1: Preparação compartilhada

**Objetivo**: Preparar o envio de convites sem criar um serviço separado.

- [X] T001 Adicionar dependência de e-mail e configuração externa de SMTP, remetente e URL pública em `pom.xml` e `src/main/resources/application.yml`, sem segredos versionados.
- [X] T002 [P] Preparar caixa SMTP de captura para a demonstração em `compose.mail-test.yaml`, `ops/New-DemoEnvironment.ps1` e `ops/init-env.sh`, usando apenas endereços e profissionais fictícios.

## Fase 2: Base comum

**Objetivo**: Garantir identidade estável, validação e persistência antes das histórias.

- [X] T003 Escrever e executar primeiro os testes de CPF, e-mail, CRM/UF, campos obrigatórios e conflitos de unicidade em `src/test/java/br/com/medclinic/domain/ProfessionalRulesTest.java` e `src/test/java/br/com/medclinic/infrastructure/ProfessionalPersistenceTest.java`; observar falha antes das regras e da migração.
- [X] T004 [P] Criar `src/main/java/br/com/medclinic/domain/Professional.java` e `src/main/java/br/com/medclinic/domain/ProfessionalRules.java`: nome completo, CPF válido de onze dígitos, e-mail, perfil e status obrigatórios; telefone opcional; CRM, UF e especialidade obrigatórios apenas para Médico; normalizar e-mail/CPF/CRM/UF sem permitir equivalentes duplicados.
- [X] T005 [P] Criar migração aditiva `src/main/resources/db/migration/V2__professionals.sql` com `professionals`, `professional_invites` e `professional_events`, UUID estável, versão, revisão de acesso, convite de 48 horas e restrições únicas de CPF, e-mail normalizado e CRM/UF inclusive para inativos; preservar V1.
- [X] T006 Criar contrato `src/main/java/br/com/medclinic/application/ProfessionalStore.java` e adaptador `src/main/java/br/com/medclinic/infrastructure/JdbcProfessionalStore.java` para transações, versões, convites e eventos; traduzir conflitos do banco em erros por campo e confirmar os testes de T003.

**Marco**: A base aceita registros fictícios com unicidade e histórico, sem alterar o cadastro de pacientes.

## Fase 3: História 1 — Cadastrar e convidar (P1, MVP)

**Objetivo**: Gerente cadastra Médico ou Secretário; o destinatário recebe convite, define senha e entra com perfil próprio.

**Teste independente**: Cadastrar cada perfil fictício, abrir o e-mail na caixa de captura, definir senha e entrar; Médico/Secretário não abrem `/profissionais`.

- [X] T007 [US1] Escrever e executar primeiro testes de cadastro transacional, auditoria, convite de uso único/vencido, falha de SMTP, login individual, bloqueio antes da senha e acesso gerencial direto em `src/test/java/br/com/medclinic/infrastructure/ProfessionalAccessTest.java`; observar falha antes da implementação.
- [X] T008 [US1] Implementar criação ativa de profissional com convite pendente e evento na mesma transação em `src/main/java/br/com/medclinic/application/ProfessionalRegistrationService.java`, incluindo mensagens “CPF já cadastrado”, “E-mail já cadastrado” e “CRM/UF já cadastrado” sem perder a entrada válida.
- [X] T009 [US1] Implementar geração aleatória de token, armazenamento apenas do hash, validade de 48 horas, invalidação do convite anterior, consumo único e gravação atômica do hash da senha em `src/main/java/br/com/medclinic/application/ProfessionalInvitationService.java` e `src/main/java/br/com/medclinic/application/InvitationMail.java`.
- [X] T010 [US1] Implementar envio SMTP após confirmação do cadastro e estados `PENDENTE`, `ENVIADO` e `FALHOU` em `src/main/java/br/com/medclinic/infrastructure/SmtpInvitationMail.java`; permitir novo convite sem recriar o profissional e nunca expor token ao gerente ou aos logs.
- [X] T011 [P] [US1] Trocar contas compartilhadas `recepcao` e `medico` por login individual via e-mail, mantendo `gerente` externo, e conferir status/revisão em cada requisição protegida em `src/main/java/br/com/medclinic/infrastructure/SecurityConfiguration.java` e `src/main/java/br/com/medclinic/infrastructure/ProfessionalSessionGuard.java`; Secretário usa a permissão interna `RECEPCAO`.
- [X] T012 [US1] Criar formulário e ficha inicial gerenciais, autorização no servidor, erros por campo e menu condicional em `src/main/java/br/com/medclinic/presentation/ProfessionalController.java`, `src/main/resources/templates/professional-form.html`, `src/main/resources/templates/professional.html` e `src/main/resources/templates/fragments.html`.
- [X] T013 [US1] Criar página pública de convite e definição/confirmação de senha com CSRF, resposta genérica a link inválido, sem cache nem referência externa, em `src/main/java/br/com/medclinic/presentation/InvitationController.java` e `src/main/resources/templates/invitation.html`; concluir os testes de T007.

**Marco**: História 1 demonstrável de ponta a ponta. O gerente não vê nem define senhas; contas compartilhadas não contornam a inativação futura.

## Fase 4: História 2 — Encontrar e atualizar (P2)

**Objetivo**: Gerente encontra profissionais por nome/perfil/status e edita sem perder mudanças concorrentes.

**Teste independente**: Preparar dois registros fictícios, filtrar e editar um; conferir conflito de versão, evento e novo convite após troca de e-mail.

- [X] T014 [P] [US2] Escrever e executar primeiro testes de busca parcial normalizada, filtros combinados, edição, conflito de versão, unicidade na edição, mudança de perfil e troca de e-mail com sessão anterior inválida em `src/test/java/br/com/medclinic/infrastructure/ProfessionalDirectoryTest.java`; observar falha antes das mudanças.
- [X] T015 [US2] Adicionar consultas paginadas por nome normalizado, perfil e status e atualização com versão esperada em `src/main/java/br/com/medclinic/infrastructure/JdbcProfessionalStore.java`, mantendo índices e unicidade de inativos.
- [X] T016 [US2] Implementar busca e edição com evento transacional, revalidação de CRM/UF para Médico, limpeza de campos médicos ao virar Secretário, revisão de acesso ao trocar perfil/e-mail e convite novo ao trocar e-mail em `src/main/java/br/com/medclinic/application/ProfessionalDirectoryService.java`.
- [X] T017 [US2] Criar lista, filtros combináveis, estado vazio, formulário de edição com versão e histórico administrativo em `src/main/java/br/com/medclinic/presentation/ProfessionalController.java`, `src/main/resources/templates/professionals.html`, `src/main/resources/templates/professional-form.html` e `src/main/resources/templates/professional.html`; concluir os testes de T014.

**Marco**: História 2 demonstrável com ficha e auditoria preservadas; e-mail antigo perde acesso.

## Fase 5: História 3 — Inativar e reativar (P2)

**Objetivo**: Gerente bloqueia e restaura acesso sem excluir o cadastro nem apagar referências históricas.

**Teste independente**: Inativar profissional conectado em outra sessão, confirmar bloqueio na próxima ação, reativar o mesmo ID e consultar os eventos.

- [X] T018 [P] [US3] Escrever e executar primeiro testes de inativação com sessão aberta, convite de inativo recusado, reativação com/sem senha, preservação do ID e histórico, e negação de ações por Médico/Secretário em `src/test/java/br/com/medclinic/infrastructure/ProfessionalStatusTest.java`; observar falha antes da implementação.
- [X] T019 [US3] Implementar transições `ATIVO` ↔ `INATIVO` com versão, revisão de acesso, invalidação de convites pendentes, evento na mesma transação e novo convite se reativado sem senha em `src/main/java/br/com/medclinic/application/ProfessionalStatusService.java`.
- [X] T020 [US3] Adicionar ações gerenciais de inativar, reativar e reenviar convite com CSRF em `src/main/java/br/com/medclinic/presentation/ProfessionalController.java` e `src/main/resources/templates/professional.html`; exibir status e `PENDENTE`/`ENVIADO`/`FALHOU` sem afirmar entrega final.
- [X] T021 [US3] Integrar transições ao bloqueio de sessão e convite em `src/main/java/br/com/medclinic/infrastructure/ProfessionalSessionGuard.java` e `src/main/java/br/com/medclinic/application/ProfessionalInvitationService.java`; concluir os testes de T018 e confirmar que nenhuma rota exclui profissionais.

**Marco**: História 3 demonstrável; dados e eventos permanecem após a inativação.

## Fase 6: Acabamento e verificação

**Objetivo**: Entregar um MVP pequeno, documentado e verificável.

- [ ] T022 Atualizar configurações e instruções de execução para remover senhas compartilhadas, configurar SMTP/URL pública por ambiente e documentar recuperação por novo convite em `compose.yaml`, `.env.example`, `ops/Start-Local.ps1`, `README.md` e `specs/002-cadastro-profissionais/quickstart.md`.
- [ ] T023 Conferir navegação por teclado, labels e mensagens dos fluxos essenciais e ajustar `src/main/resources/templates/professionals.html`, `src/main/resources/templates/professional-form.html`, `src/main/resources/templates/invitation.html` e `src/main/resources/static/style.css` quando necessário.
- [ ] T024 Executar `mvnw.cmd test` e `mvnw.cmd verify spotless:check`, seguir os cenários possíveis de `specs/002-cadastro-profissionais/quickstart.md` com dados fictícios e registrar resultados e limites reais em `docs/validation/002-cadastro-profissionais/verification.md`.

## Dependências e ordem

- Preparação T001–T002 → base T003–T006 → História 1 T007–T013. A História 1 é o primeiro incremento utilizável e deve ser validada antes das demais.
- Histórias 2 e 3 dependem do cadastro e login da História 1. Depois disso, podem avançar em paralelo onde usam serviços próprios; a integração em `ProfessionalController`, `JdbcProfessionalStore` e `ProfessionalInvitationService` deve ser coordenada.
- T022–T024 dependem das três histórias. Em cada fase, escrever testes críticos primeiro, observar falha, implementar, confirmar os testes e fazer um commit por tarefa concluída.
- Não marcar como concluída uma tarefa de execução externa ou manual apenas porque o roteiro foi escrito.

## Exemplos de trabalho paralelo

- T001 e T002 podem ser feitos em paralelo: dependência/configuração da aplicação e caixa SMTP de demonstração usam arquivos distintos. T003 começa após a preparação.
- Após T003, T004 e T005 podem avançar em paralelo: regras de domínio e migração SQL usam arquivos distintos.
- Após T009, T010 e T011 podem avançar em paralelo: adaptador SMTP e configuração de autenticação têm arquivos diferentes, usando o contrato já definido.
- Após o marco da História 1, T014 pode ser preparado em paralelo com T018: testes de busca/edição e de status ficam em classes distintas. As implementações que tocam arquivos compartilhados exigem integração sequencial.

## Estratégia de implementação

1. Entregar T001–T013 como MVP inicial: gerente cadastra e convida, profissional define senha e entra, permissões funcionam.
2. Validar a História 1 isoladamente; então acrescentar T014–T017 para busca/edição e T018–T021 para status, conferindo cada história com seus próprios dados fictícios.
3. Finalizar T022–T024, revisar o roteiro e registrar apenas verificações de fato executadas. Agenda, check-in, painel médico e faturamento continuam fora do escopo.
