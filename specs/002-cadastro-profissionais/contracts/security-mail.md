# Contrato de segurança e e-mail — Cadastro de profissionais

## Identidade e sessões

- `gerente` permanece conta administrativa inicial configurada por segredo externo. Não criar Gerente pelo formulário de profissionais.
- Médico e Secretário entram com e-mail normalizado e senha própria. Secretário recebe autorização interna `RECEPCAO`; Médico recebe `MEDICO`.
- As contas compartilhadas `medico` e `recepcao` deixam de autenticar. Senhas antigas de demonstração não podem contornar a inativação.
- O principal da sessão contém UUID do profissional e revisão de acesso, não depende do e-mail mutável como identidade estável. Em cada requisição protegida, confirmar status, e-mail/perfil atuais e revisão; divergência encerra a sessão antes da ação.
- Acesso exige profissional ativo e `password_hash` presente. Troca de e-mail remove a credencial antiga e exige novo convite. Troca de perfil ou status exige novo login quando o acesso voltar a ser permitido.
- Gerente é a única autoridade para leitura e alteração de profissionais. A checagem também ocorre no serviço de aplicação. Continuam valendo CSRF, cookies HttpOnly/SameSite e proteção de dados exibidos.

## Convite

- Token aleatório de pelo menos 256 bits; persistir somente hash, sem token ou senha em log, auditoria, URL de redirecionamento ou resposta ao gerente.
- Validade de 48 horas, uso único e associação ao e-mail atual e profissional ativo. Novo convite invalida anteriores; inativação torna qualquer link inutilizável.
- Aceitação e gravação do hash da senha ocorrem atomicamente. Uso repetido, vencimento e concorrência não podem redefinir a senha duas vezes.
- Página de convite e formulário de senha têm resposta genérica quando o link é inválido. Desabilitar cache e envio de referência externa nessa página para não vazar o token.
- Recuperação de acesso no MVP: gerente emite novo convite para o e-mail cadastrado; a senha anterior deixa de valer quando o novo convite for consumido. O gerente nunca recebe ou define a senha.

## Envio

- Contrato de envio: destinatário = e-mail cadastrado; assunto e corpo neutros, com link de uso único e prazo. Não incluir CPF, CRM, dados de pacientes ou senha.
- SMTP, remetente e URL pública vêm de configuração externa. A falta ou falha do SMTP não cria identidade duplicada: o convite fica `PENDENTE`/`FALHOU`, e o gerente pode emitir outro.
- Persistir cadastro e convite pendente antes de enviar. Enviar após a confirmação da transação. Registrar `ENVIADO` apenas após aceitação pelo servidor SMTP; isso não comprova leitura nem entrega final.
- Em desenvolvimento e no roteiro de teste, usar caixa de captura local e profissionais fictícios. Em ambiente publicado, configurar SMTP e endereço público HTTPS antes de emitir convites.
- A auditoria registra criação, edição, status, emissão/reenvio e resultado de envio por identificador estável, sem token, senha ou conteúdo da mensagem.
