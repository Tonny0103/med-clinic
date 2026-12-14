# Pesquisa e decisões — Cadastro de profissionais

Pesquisa baseada na especificação, constituição 2.0.0 e código atual do projeto. Não há esclarecimentos técnicos pendentes para iniciar o desenho.

## Identidade e autenticação

**Decisão**: Manter apenas `gerente` como conta inicial externa. Substituir `recepcao` e `medico` compartilhados por contas individuais em banco. O e-mail normalizado identifica o login; o principal autenticado carrega UUID estável e revisão de acesso. Mapear Secretário ao papel interno `RECEPCAO`, preservando as permissões atuais de pacientes.

**Motivo**: Contas compartilhadas impedem inativação individual e auditoria confiável. A revisão de acesso evita que uma sessão guarde um perfil antigo.

**Alternativas**: Manter contas de demonstração compartilhadas foi rejeitado por contornar o bloqueio; criar contas de gerente no mesmo cadastro foi adiado porque o pedido só cobre médicos e secretários.

**Decisão**: Consultar status, e-mail e revisão da conta em cada requisição autenticada. Inativação, troca de e-mail e troca de perfil incrementam a revisão; sessões antigas são encerradas e novo login exige os dados atuais.

**Motivo**: As permissões de uma sessão já aberta não mudam apenas com uma consulta no login.

**Alternativas**: Verificar só no login deixa sessões de inativos válidas; procurar e invalidar todas as sessões do servidor adicionaria infraestrutura desnecessária.

## Persistência e conflitos

**Decisão**: Criar tabelas relacionais de profissionais, convites e eventos do profissional em migração aditiva V2. UUID imutável é a referência futura de agenda/atendimento. Índices únicos sobre CPF e e-mail normalizados e CRM/UF de médicos valem também para inativos. Usar versão otimista nas edições e transação para cadastro/status/auditoria.

**Motivo**: O banco resolve tentativas concorrentes; a versão evita perda silenciosa de edições. O histórico de profissionais não se confunde com a auditoria centrada em pacientes.

**Alternativas**: Agregar tudo em texto JSON complicaria busca e unicidade; reutilizar `audit_events.patient_id` confundiria identidades; validar duplicidade só na aplicação deixaria corrida.

**Decisão**: Reusar a validação de CPF existente, sem reutilizar a reserva de CPF dos pacientes. Normalizar e-mail em minúsculas e sem espaços nas pontas, CPF em dígitos, CRM em formato canônico e UF em maiúsculas.

**Motivo**: A especificação permite que um profissional também seja paciente e exige impedir duplicatas de formatação.

**Alternativas**: Impor CPF único entre pacientes e profissionais impediria um caso legítimo não solicitado.

## Convite e e-mail

**Decisão**: Gerar token aleatório forte, guardar apenas hash, limitar a 48 horas e a um convite vigente por profissional. Aceitação consome o convite e grava somente hash da senha. Edição de e-mail limpa o acesso anterior e cria convite novo; reativação sem senha também cria convite. Reenvio e recuperação de acesso usam o mesmo fluxo de convite pelo gerente.

**Motivo**: O gerente nunca conhece a senha; links usados, vencidos ou revogados não concedem acesso.

**Alternativas**: Senha temporária criada pelo gerente viola o pedido; token sem prazo amplia exposição; recuperação totalmente autônoma por e-mail adicionaria fluxo não pedido.

**Decisão**: Registrar o convite como `PENDENTE` na transação, enviar por SMTP após confirmação do banco e registrar `ENVIADO` quando o servidor de e-mail aceitar, ou `FALHOU` quando recusar. Se a aplicação parar entre etapas, o estado continua pendente e o gerente pode emitir novo convite. Não guardar o token em texto persistido nem prometer entrega na caixa final.

**Motivo**: Evita envio de convite para cadastro revertido e evita guardar um link de acesso recuperável no banco. O reenvio resolve falha sem duplicar profissional.

**Alternativas**: Outbox com link completo seria mais resiliente a quedas, mas exigiria guardar segredo recuperável e mais operação; enviar dentro da transação pode entregar link para registro que sofreu rollback. Para o MVP pequeno, estado pendente e reenvio explícito são proporcionais.

**Decisão**: Usar SMTP configurado por ambiente, URL pública configurada e caixa de captura local para validação com dados fictícios.

**Motivo**: O requisito de receber e-mail precisa ser demonstrável sem enviar dados fictícios a destinatários reais.

**Alternativas**: Mostrar o link na tela do gerente viola a separação de credenciais; adiar e-mail deixa o critério principal sem comprovação.

## Pontos do projeto atual a ajustar

- `SecurityConfiguration` cria três contas em memória; `application.yml`, Compose e scripts exigem senhas compartilhadas de médico e recepção.
- `Actor` e as rotas de pacientes usam o papel interno `RECEPCAO`; o rótulo Secretário pode usar esse papel sem alterar as permissões clínicas existentes.
- `JdbcClinicStore` oferece transações, controle de versão e auditoria de pacientes; o novo fluxo terá porta própria para profissionais.
- `Rules` já contém validação de CPF. A migração V1 permanece intacta; V2 adiciona as tabelas necessárias.
