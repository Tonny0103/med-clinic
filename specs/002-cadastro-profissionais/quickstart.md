# Roteiro de validação — Cadastro de profissionais

Este roteiro descreve a validação a executar **após a implementação**. Use apenas nomes, CPFs válidos de teste e caixas de e-mail de captura; não use dados de trabalhadores reais.

## Preparação

1. Configure JDK 21 e os segredos locais ignorados pelo Git. Para convites locais, use o Mailpit em `compose.mail-test.yaml`, com remetente e `PUBLIC_URL` acessível ao navegador. O link só aparece na caixa de captura, não na tela do gerente.
2. Inicie com `docker compose -f compose.yaml -f compose.mail-test.yaml up -d --build`. Abra a aplicação em `http://localhost:8080` e a caixa de captura em `http://localhost:8025`.
3. Execute `./mvnw test` e `./mvnw verify spotless:check` no Linux, ou `.\mvnw.cmd test` e `.\mvnw.cmd verify spotless:check` no Windows. Registre o resultado real, sem presumir aprovação.

## Fluxos essenciais

1. Entre como gerente. O menu “Profissionais” deve aparecer. Cadastre um Secretário fictício com nome, CPF válido e e-mail; deixe telefone vazio. Confirme status ativo e convite aceito pela caixa SMTP. Cronometre o cadastro: meta inferior a 2 minutos.
2. Abra o convite recebido, defina a própria senha e entre com o e-mail. Confirme que o Secretário acessa as funções de recepção já permitidas e não abre `/profissionais`, inclusive por URL direta.
3. Cadastre um Médico com CRM, UF e especialidade. Ative o convite e confira que ele consegue entrar com perfil Médico, mas não editar pacientes nem consultar profissionais.
4. Tente cadastrar outro profissional com o mesmo CPF e depois o mesmo e-mail. Tente duplicar CRM/UF com outro Médico. Cada tentativa deve falhar com mensagem no campo correto; um CRM igual em UF diferente deve ser aceito.
5. Na lista, busque parte do nome e combine perfil e status. Edite telefone e especialidade; confira evento com autor e horário. Tente salvar formulário aberto antes de outra edição e confirme o aviso de conflito.
6. Com o profissional conectado em outro navegador, inative-o como gerente. A próxima ação do profissional deve ser recusada. A ficha e os eventos devem permanecer. Reative-o e confirme retorno pelo mesmo cadastro.
7. Troque o e-mail de um profissional. O endereço antigo e a sessão anterior devem perder acesso; um novo convite deve chegar ao novo endereço. Use o link duas vezes: só a primeira definição de senha deve funcionar.
8. Interrompa o SMTP de captura e reenvie convite para um profissional fictício. A ficha deve mostrar falha ou pendência sem afirmar entrega; restaure SMTP, reenvie e conclua a ativação.

Se o profissional esquecer a senha, o gerente pode reenviar um novo convite de acesso. O convite anterior deixa de valer; o gerente não define nem consulta a senha.

## Conferência final

Consulte [modelo de dados](data-model.md), [contrato web](contracts/web.md) e [segurança/e-mail](contracts/security-mail.md) para detalhes de estado e permissão. Verifique que nenhum token, senha ou CPF completo foi gravado em logs/eventos. Registre somente verificações efetivamente executadas em `docs/validation/002-cadastro-profissionais/verification.md` durante a implementação.
