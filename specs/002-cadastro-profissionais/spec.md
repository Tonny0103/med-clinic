# Especificação da funcionalidade: Cadastro de profissionais

**Branch de trabalho**: `dev`  
**Criada em**: 2026-12-14  
**Status**: Rascunho pronto para planejamento  
**Origem**: Pedido do usuário para um cadastro simples de médicos e secretários, restrito ao gerente, com convite de acesso por e-mail.

## Cenários de usuário e testes *(obrigatório)*

### História 1 — Cadastrar e convidar um profissional (Prioridade: P1)

Como gerente, quero registrar um médico ou secretário e enviar um convite para que a pessoa defina sua própria senha e acesse o sistema com seu e-mail.

**Por que é prioridade**: O cadastro com acesso individual é a base das futuras funcionalidades de agenda e atendimento.

**Teste independente**: Cadastrar um profissional fictício, receber o convite em uma caixa de teste, definir a senha e entrar com o perfil correto.

**Cenários de aceitação**:

1. **Dado** um gerente autenticado, **quando** informa nome completo, CPF válido, e-mail e perfil Secretário, **então** o cadastro é criado como ativo, o convite é enviado ao e-mail informado e o gerente não vê nem define senha.
2. **Dado** um gerente autenticado, **quando** cadastra Médico com os dados comuns, CRM, UF e especialidade, **então** o médico recebe convite e pode ativar o acesso com seu e-mail.
3. **Dado** um convite válido, **quando** o destinatário define sua senha, **então** o convite deixa de poder ser reutilizado e o profissional consegue entrar com o perfil cadastrado.
4. **Dado** um convite ainda não concluído, **quando** alguém tenta entrar como esse profissional, **então** o acesso é recusado sem revelar sua senha ou o conteúdo do convite.
5. **Dado** um CPF, e-mail ou CRM/UF já cadastrado para outro profissional, inclusive inativo, **quando** o gerente tenta salvar, **então** o cadastro não é duplicado e o campo em conflito recebe uma mensagem clara.
6. **Dado** um usuário Médico ou Secretário, **quando** tenta abrir a lista, os formulários ou executar ações de cadastro por acesso direto, **então** o acesso é negado.

---

### História 2 — Encontrar e atualizar profissionais (Prioridade: P2)

Como gerente, quero localizar profissionais e corrigir seus dados, mantendo o registro de quem alterou cada cadastro.

**Por que é prioridade**: Os dados precisam continuar úteis e confiáveis após o primeiro cadastro.

**Teste independente**: Criar dois profissionais fictícios, pesquisar pelo nome, filtrar por perfil e status e editar um registro.

**Cenários de aceitação**:

1. **Dado** um conjunto de profissionais, **quando** o gerente busca por nome e filtra por perfil ou status, **então** a lista exibe apenas os registros correspondentes, inclusive inativos quando solicitados, e permite limpar os filtros.
2. **Dado** um profissional existente, **quando** o gerente altera dados válidos, **então** a ficha passa a mostrar os novos valores e a alteração registra data, hora e autor.
3. **Dado** um médico, **quando** o gerente edita CRM, UF ou especialidade, **então** os campos obrigatórios e a unicidade de CRM/UF são revalidados.
4. **Dado** um e-mail alterado, **quando** a edição é concluída, **então** o endereço anterior deixa de identificar o acesso, os acessos em andamento são encerrados e um convite para definir nova senha é enviado ao novo endereço.
5. **Dado** dois gerentes editando o mesmo cadastro, **quando** o segundo tenta salvar uma versão antiga, **então** recebe aviso de conflito e nenhuma alteração silenciosa substitui a primeira.

---

### História 3 — Inativar e reativar sem perder histórico (Prioridade: P2)

Como gerente, quero suspender e restaurar o acesso de profissionais sem apagar suas identidades ou referências futuras de consultas.

**Por que é prioridade**: A saída e o retorno de pessoas da equipe não devem comprometer o histórico da clínica.

**Teste independente**: Inativar um profissional com acesso ativo, verificar o bloqueio imediato, reativá-lo e conferir a preservação do cadastro.

**Cenários de aceitação**:

1. **Dado** um profissional ativo, **quando** o gerente o inativa, **então** novos acessos e sessões existentes deixam de autorizar uso do sistema, mas cadastro e registros anteriores permanecem.
2. **Dado** um profissional inativo, **quando** o gerente o reativa, **então** o mesmo cadastro volta a ficar ativo; se já tinha senha, pode voltar a entrar, e se ainda não tinha, recebe novo convite.
3. **Dado** um convite pendente para profissional inativo, **quando** o link é utilizado, **então** não permite definir senha nem entrar enquanto o cadastro estiver inativo.
4. **Dado** um profissional existente, **quando** o gerente consulta a ficha, **então** vê o status e o histórico de criação, edição e mudanças de status com data, hora e autor; não encontra opção de exclusão definitiva.

### Casos extremos

- CPF inválido, e-mail malformado, nome vazio ou, para médico, CRM/UF/especialidade ausentes: impedir o salvamento e indicar os campos a corrigir. Telefone vazio é aceito.
- Diferenças de caixa ou espaços no e-mail, e formatação de CPF ou CRM/UF, não podem permitir duplicatas equivalentes.
- Convite vencido, usado ou invalidado por edição de e-mail, inativação ou novo convite: explicar que o link não é mais válido e orientar contato com a gerência, sem revelar se outra conta existe.
- Falha no envio do convite: o gerente vê que o acesso ainda não foi disponibilizado e pode reenviar sem duplicar o profissional; nenhum convite é anunciado como entregue quando não foi.
- Tentativas simultâneas de cadastro com o mesmo identificador: somente um registro é criado; o outro recebe erro de conflito.
- Alteração de perfil: as permissões passam a corresponder ao perfil atual, inclusive em sessões já abertas; campos exclusivos de médico são exigidos para mudança para Médico e não aparecem como dados atuais de Secretário.

## Requisitos *(obrigatório)*

### Requisitos funcionais

- **RF-001**: Somente o Gerente DEVE poder listar, buscar, consultar, criar, editar, inativar, reativar e reenviar convites de profissionais; as restrições DEVEM valer também para acesso direto às ações.
- **RF-002**: O cadastro DEVE conter nome completo, CPF, e-mail, perfil e status. Telefone/WhatsApp é opcional. Perfil DEVE ser Médico ou Secretário; status DEVE ser ativo ou inativo.
- **RF-003**: Para Médico, CRM, UF do CRM e especialidade são obrigatórios. Esses campos não são exigidos para Secretário.
- **RF-004**: O sistema DEVE validar o CPF e o formato do e-mail, impedir CPF e e-mail repetidos entre profissionais e impedir a repetição de CRM + UF entre médicos, considerando também profissionais inativos.
- **RF-005**: O sistema DEVE mostrar erros claros nos campos correspondentes, incluindo “CPF já cadastrado”, “E-mail já cadastrado” e “CRM/UF já cadastrado”, sem perder os demais dados digitados.
- **RF-006**: Ao cadastrar um profissional, o sistema DEVE enviar convite ao e-mail cadastrado para definição da própria senha. O gerente NÃO DEVE ver, escolher ou redefinir a senha do profissional.
- **RF-007**: O convite DEVE ser individual, de uso único e com validade limitada; o gerente DEVE poder reenviá-lo quando estiver pendente, vencido ou houver falha de entrega. Um novo convite invalida os anteriores.
- **RF-008**: O e-mail cadastrado DEVE ser o identificador de entrada do profissional. Antes de definir a senha por convite, o profissional NÃO DEVE poder entrar.
- **RF-009**: Profissionais inativos NÃO DEVEM conseguir entrar nem continuar usando sessões abertas. Convites de inativos NÃO DEVEM conceder acesso.
- **RF-010**: O gerente DEVE poder buscar por nome e combinar filtros de perfil e status, identificar resultados vazios e acessar a ficha de cada profissional.
- **RF-011**: O gerente DEVE poder editar os dados do profissional, inclusive perfil, preservando a mesma identidade e impedindo que uma edição antiga sobrescreva silenciosamente outra mais recente.
- **RF-012**: Ao alterar o e-mail, o endereço anterior DEVE perder o acesso, as sessões existentes DEVEM deixar de autorizar uso e o novo endereço DEVE receber convite para definir senha própria.
- **RF-013**: Inativação e reativação DEVEM manter o mesmo cadastro e todos os identificadores históricos. Não DEVE existir exclusão definitiva nesta funcionalidade.
- **RF-014**: Toda criação, edição, inativação e reativação DEVE registrar data/hora, ator e ação, sem expor senha ou conteúdo do convite. Convites e mudanças de acesso também DEVEM deixar registro administrativo verificável.
- **RF-015**: O sistema DEVE indicar ao gerente quando o convite não pôde ser entregue e permitir nova tentativa sem criar cadastro duplicado.
- **RF-016**: A entrada no sistema DEVE aplicar o perfil atual do profissional; a mudança de perfil ou status DEVE surtir efeito também para sessões já abertas.

### Entidades principais

- **Profissional**: identidade estável, nome, CPF, e-mail de acesso, telefone opcional, perfil, status e dados de médico quando aplicáveis.
- **Convite de acesso**: destinatário, validade, estado de uso/entrega e vínculo com o profissional; não contém senha visível ao gerente.
- **Registro de alteração**: ação sobre o profissional, data/hora e gerente responsável, preservado após inativação.

### Limites e dependências

- Esta entrega prepara identidades para agenda, check-in e painel médico futuros, mas não cria essas funcionalidades.
- Ficam fora do escopo horários de atendimento, convênios aceitos, valores de consulta, foto, endereço, anexos, perfis personalizados e importação em massa.
- A entrega depende de envio de e-mail para convites e da integração das contas individuais à autenticação já existente. A forma de disponibilizar o envio na demonstração será definida no planejamento, sem substituir o requisito de receber o convite.
- Os profissionais desta funcionalidade são pessoas da equipe; o cadastro administrativo de pacientes continua separado.

## Critérios de sucesso *(obrigatório)*

### Resultados mensuráveis

- **CS-001**: Em uma demonstração com dados preparados, um gerente consegue cadastrar um médico ou secretário em menos de 2 minutos por profissional.
- **CS-002**: Em todos os cenários de aceitação, o destinatário de um convite válido consegue definir a própria senha e entrar com o perfil correto; o gerente não tem acesso a essa senha.
- **CS-003**: Em todos os testes de duplicidade e concorrência, não há dois profissionais com o mesmo CPF ou e-mail, nem dois médicos com o mesmo CRM/UF.
- **CS-004**: Em todos os testes de inativação, o profissional perde o acesso imediatamente e sua ficha e seus registros anteriores continuam consultáveis pelo gerente.
- **CS-005**: Em todos os testes de permissão, Médico e Secretário não conseguem consultar nem alterar o cadastro de profissionais, inclusive por acesso direto.
- **CS-006**: Em todos os testes de criação, edição e mudança de status, o gerente consegue identificar quem realizou a ação e quando.
- **CS-007**: Em uma lista de algumas dezenas de profissionais fictícios, o gerente consegue localizar um registro por nome e combinar filtros de perfil e status em até 30 segundos.

## Premissas

- CPF, e-mail e CRM/UF são únicos dentro do conjunto de profissionais. O cadastro de pacientes tem finalidade diferente e não bloqueia que um profissional também seja paciente.
- Um profissional novo começa ativo, mas seu acesso permanece pendente até definir senha por convite. Status do cadastro e situação do convite são informações distintas.
- Convites expiram em 48 horas; o gerente pode reenviar um novo convite. O link informa apenas o necessário para concluir a ativação.
- CRM/UF é validado quanto ao preenchimento e à unicidade, sem consulta externa ao conselho profissional neste MVP.
- O Gerente permanece uma conta administrativa separada do cadastro de médicos e secretários. As contas de demonstração existentes deverão ser ajustadas no planejamento para não contornar inativação e acesso individual.
- Senhas são definidas apenas pelo próprio profissional. Recuperação de senha após convite concluído não foi solicitada; o planejamento deve prever uma forma simples e segura de recuperar acesso sem o gerente conhecer a senha.
- A especificação usa somente profissionais fictícios na demonstração; não autoriza dados reais de trabalhadores ou pacientes.
