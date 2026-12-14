# Modelo de dados — Cadastro de profissionais

## Profissional

| Campo | Regra |
| --- | --- |
| `id` | UUID estável; chave primária e referência futura de agenda/atendimento. |
| `name`, `name_normalized` | Nome completo obrigatório; versão normalizada para busca. |
| `cpf` | Onze dígitos válidos; único entre profissionais, inclusive inativos. |
| `email`, `email_normalized` | E-mail obrigatório; forma normalizada única e identificador de login. |
| `phone` | Telefone/WhatsApp opcional. |
| `role` | `MEDICO` ou `SECRETARIO`; Secretário usa autorização interna `RECEPCAO`. |
| `status` | `ATIVO` ou `INATIVO`; inicial `ATIVO`. |
| `crm`, `crm_normalized`, `crm_uf`, `specialty` | Obrigatórios para Médico; vazios para Secretário. Par CRM normalizado + UF único entre médicos, inclusive inativos. Não há validação externa no conselho. |
| `password_hash` | Nulo até conclusão do convite; nunca retornado à interface gerencial. |
| `version` | Incrementada a cada edição ou mudança de status; evita sobrescrita. |
| `access_revision` | Incrementada em troca de perfil, e-mail, senha ou status; invalida sessões anteriores. |
| `created_at`, `updated_at` | Instantes para consulta administrativa. |

**Restrições no banco**: chaves únicas em `cpf`, `email_normalized` e `(crm_normalized, crm_uf)`. A regra de Médico exige CRM/UF/especialidade; a de Secretário exige que esses campos não sejam exibidos como dados atuais. A validação de entrada e as restrições no banco devem resultar em mensagens por campo, inclusive em corrida.

**Transições**: criação `ATIVO` sem senha → convite pendente → senha definida e acesso disponível. `ATIVO` ↔ `INATIVO` preserva ID e campos históricos. Inativação bloqueia autenticação e uso de sessão; reativação reutiliza senha existente ou cria novo convite se não houver senha. Troca de e-mail apaga a senha anterior e exige novo convite. Troca de perfil mantém ID, atualiza revisão e exige novo login.

## Convite de acesso

| Campo | Regra |
| --- | --- |
| `id` | Identificador do convite. |
| `professional_id` | Referência ao profissional, nunca a paciente. |
| `token_hash` | Hash do token aleatório; único. Token original existe somente no link enviado. |
| `recipient_email` | Endereço do convite, igual ao e-mail atual ao aceitar. |
| `created_at`, `expires_at`, `consumed_at`, `invalidated_at` | Prazo de 48 horas e uso único. |
| `delivery_status` | `PENDENTE`, `ENVIADO` ou `FALHOU`. Indica aceitação pelo servidor SMTP, não leitura pelo destinatário. |

Um novo convite invalida o anterior. Só um convite não consumido e não invalidado pode ser usado por profissional. Aceitar exige token correto, prazo válido, e-mail atual e status `ATIVO`; consumo e gravação da senha ocorrem na mesma transação. Falha de envio permite reenvio sem recriar profissional.

## Evento do profissional

| Campo | Regra |
| --- | --- |
| `id`, `professional_id` | Identificam o evento e o cadastro afetado. |
| `occurred_at` | Instante da ação. |
| `actor_id`, `actor_role` | Gerente que executou a mudança; na ativação, referência estável do profissional. |
| `operation` | Criação, edição, inativação, reativação, convite/reenvio, ativação de acesso ou falha de envio. |
| `changed_fields`, `outcome` | Nomes dos campos afetados e resultado, sem valores sensíveis. |

Criar/editar/mudar status e registrar o evento correspondente na mesma transação. Eventos permanecem após inativação; não existe exclusão definitiva. O token, senha, CPF completo e conteúdo do e-mail não entram no evento.

## Relacionamentos e migração

- `professionals` 1:N `professional_invites` e 1:N `professional_events`.
- Nova migração V2 aditiva. Não alterar nem apagar pacientes, identidades ou eventos históricos da V1.
- Contas compartilhadas atuais de recepção/médico não são profissionais migrados. Removê-las da autenticação; criar profissionais fictícios pelo gerente e convidá-los para a demonstração.
