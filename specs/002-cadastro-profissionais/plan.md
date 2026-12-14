# Plano de implementação: Cadastro de profissionais

**Branch**: `dev` | **Data**: 2026-12-14 | **Especificação**: [spec.md](spec.md)

**Entrada**: MVP de cadastro de médicos e secretários, restrito ao gerente, com convites individuais de acesso por e-mail.

## Resumo

Adicionar cadastro administrativo, busca, edição e ciclo ativo/inativo de profissionais. Persistir identidades e convites em tabelas próprias; usar autenticação individual por e-mail e senha definida pelo convidado. Manter a conta inicial do gerente configurada externamente. Remover os logins compartilhados de médico e recepção para que a inativação tenha efeito real. Uma verificação da situação da conta em cada requisição protegida invalida sessões após inativação, troca de e-mail ou perfil.

## Contexto técnico

**Linguagem/versão**: Java 21

**Dependências principais**: Spring Boot 4.1.2, MVC, Thymeleaf, Security, JDBC, Flyway; adicionar suporte de envio SMTP

**Armazenamento**: PostgreSQL 17 em demonstração hospedada; H2 em desenvolvimento e testes

**Testes**: JUnit/Spring Test com Maven Wrapper, testes essenciais escritos antes das regras críticas

**Plataforma alvo**: Aplicação web em uma clínica pequena, executada localmente ou em VM via Compose

**Tipo de projeto**: Monólito web com páginas HTML renderizadas no servidor

**Meta de desempenho**: Busca e filtros utilizáveis em até 30 segundos para algumas dezenas de profissionais; cadastro em menos de 2 minutos

**Restrições**: Segredos fora do Git; convites e senhas fora de logs/auditoria; nenhuma leitura clínica neste módulo; envios reais de e-mail exigem SMTP configurado

**Escala/escopo**: Poucos usuários e dezenas de profissionais fictícios; sem agenda, faturamento ou perfis personalizados

## Verificação da constituição

**Antes da pesquisa — aprovado**:

- I: cadastro simples, dados fictícios, sem expandir agenda ou atendimento.
- II: domínio Java puro para validação/estado; aplicação por contratos; JDBC e apresentação seguem camadas existentes. SMTP é uma dependência demonstrada pelo requisito explícito de convite.
- III: testes focados em identidade, permissões, convite, preservação e transações; roteiro manual curto.
- IV: autorização no servidor, CSRF, sessão revogada por status/perfil, token e senha protegidos; formulários acessíveis.
- V: mesma VM e banco da aplicação; SMTP externo configurável, sem serviço novo obrigatório dentro da VM.

**Após o desenho — aprovado**: As três tabelas novas e o adaptador de e-mail atendem às necessidades de identidade, convite e histórico sem criar módulo genérico de RH ou serviço separado. A migração é aditiva para dados de pacientes. O login compartilhado de médico/recepção precisa ser removido porque permitiria contornar a inativação; o gerente permanece como conta inicial separada. Nenhuma exceção à constituição exige justificativa de complexidade.

## Estrutura do projeto

### Documentação desta funcionalidade

```text
specs/002-cadastro-profissionais/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   ├── web.md
│   └── security-mail.md
└── tasks.md                 # Criado na etapa $speckit-tasks
```

### Código fonte

```text
src/main/java/br/com/medclinic/
├── domain/                  # Profissional e regras de CPF, e-mail, CRM/UF e status
├── application/             # Serviços de cadastro, convite e portas de persistência/e-mail
├── infrastructure/          # JDBC, migração, autenticação, guarda de sessão e SMTP
└── presentation/            # Rotas e páginas de gerente e definição de senha
src/main/resources/
├── db/migration/             # V2 para profissionais, convites e auditoria
├── templates/                # Lista, formulário, ficha, convite e login ajustado
└── application.yml           # Configuração externa de SMTP e URL pública
src/test/java/br/com/medclinic/ # Testes essenciais das regras e fluxos críticos
ops/                         # Configuração local de e-mail de teste e demonstração
```

**Decisão de estrutura**: Estender as camadas e a aplicação existentes. Não criar subprojeto nem serviço separado.

## Sequência de execução para a próxima etapa

1. Definir testes críticos e migração de identidade/convite/auditoria; validar unicidade também sob concorrência.
2. Implementar cadastro e busca gerenciais, edição com versão, inativação e reativação, com auditoria na mesma transação.
3. Implementar convite de uso único, senha própria, envio SMTP com estado de falha/reenvio e bloqueio de acesso antes da ativação.
4. Trocar os logins compartilhados por contas individuais; verificar status e revisão de acesso em cada requisição, preservando o gerente inicial.
5. Ajustar páginas, configuração, roteiro e demonstração; executar `mvnw.cmd test` e `mvnw.cmd verify spotless:check` e registrar somente o que foi verificado.

## Complexidade

Nenhuma violação da constituição. O envio SMTP é necessário para cumprir o convite por e-mail; o controle por requisição é necessário para que inativação e mudança de perfil afetem sessões já abertas.
