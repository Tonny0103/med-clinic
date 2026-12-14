# Contrato web — Cadastro de profissionais

Páginas HTML renderizadas no servidor. Todas as ações que alteram estado usam POST com CSRF. As rotas de profissionais exigem Gerente no servidor e na aplicação; Médico/Secretário recebem acesso negado mesmo por URL direta.

| Método e rota | Acesso | Entrada / resultado |
| --- | --- | --- |
| `GET /profissionais` | Gerente | Lista com `nome`, `perfil`, `status` e `pagina` opcionais; nome busca parcial normalizada, filtros combináveis, paginação e estado vazio. |
| `GET /profissionais/novo` | Gerente | Formulário com campos comuns e campos de Médico condicionais. |
| `POST /profissionais` | Gerente | Cria cadastro ativo e convite; redireciona para ficha com situação de envio. Erros por campo preservam valores digitados. |
| `GET /profissionais/{id}` | Gerente | Ficha, status, situação do convite e eventos administrativos; nunca mostra senha, token ou link. |
| `GET /profissionais/{id}/editar` | Gerente | Formulário com versão atual. |
| `POST /profissionais/{id}/editar` | Gerente | Atualiza dados com versão esperada; conflito pede reabrir e revisar. Troca de e-mail inicia convite novo. |
| `POST /profissionais/{id}/inativar` | Gerente | Confirma mudança de status, encerra acesso e preserva histórico. |
| `POST /profissionais/{id}/reativar` | Gerente | Restaura o mesmo cadastro; cria convite se ainda não houver senha. |
| `POST /profissionais/{id}/convite` | Gerente | Emite novo convite para endereço atual; invalida convite anterior; informa aceitação ou falha de envio. |
| `GET /convites/{token}` | Público | Formulário de definição de senha somente para token válido; respostas genéricas para inválido, usado, vencido ou inativo. |
| `POST /convites/{token}` | Público, com CSRF | Define e confirma senha, consome o token uma vez e orienta entrada pelo e-mail. |
| `GET/POST /login` | Público | Mantém a entrada do gerente e aceita e-mail de profissional ativo com senha definida. |

## Validação e mensagens

- Campos comuns: nome completo, CPF, e-mail e perfil obrigatórios; telefone opcional. Médico exige CRM, UF e especialidade.
- Duplicatas retornam “CPF já cadastrado”, “E-mail já cadastrado” ou “CRM/UF já cadastrado” no campo correspondente. CPF inválido e e-mail malformado recebem mensagens específicas.
- Formulários de edição usam `version`; versão obsoleta não altera o registro e mostra aviso de conflito.
- O formulário de convite não revela se outra conta existe, nem repete o token após uso. Definir senha exige confirmação e uma regra mínima de comprimento a ser exibida no formulário.
- Falha de SMTP mostra “Convite não enviado; tente reenviar” ao gerente. `PENDENTE` não é rotulado como entregue. `ENVIADO` significa aceito pelo servidor de e-mail.
- Após criação e edição, os campos não sensíveis permanecem visíveis na ficha; CPF pode ser apresentado de forma administrativa ao gerente, mas não entra em URLs ou logs.

## Navegação

O menu “Profissionais” aparece somente para gerente. A autorização do servidor continua obrigatória. A lista oferece limpar filtros, inclui status de modo explícito e abre a ficha. A ficha oferece edição, mudança de status e reenvio quando cabível. Campos de Médico são mostrados e validados de acordo com o perfil. Labels, mensagens associadas aos campos, foco e teclado seguem os fragmentos compartilhados do projeto.
