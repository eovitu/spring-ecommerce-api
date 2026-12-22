# Ambiente de demonstração

O perfil `demo` sobe a API com Swagger público, uma conta de teste e quatro produtos com estoque.
Ele fica desligado por padrão. Não o ative em um ambiente com dados reais.

## O que muda com o perfil

- `/` abre o Swagger sem login. As rotas protegidas continuam exigindo token.
- A conta `demo@example.com`, com senha `Demo@2026`, tem papel USER e não pode ser alterada.
- Cada usuário pode ter até 30 pedidos ativos, porque a conta é compartilhada.
- A API confia nos cabeçalhos do proxy da hospedagem para saber o IP e o protocolo do visitante.

## Hospedagem

| Parte | Serviço |
|---|---|
| API | Render, plano Free |
| PostgreSQL | Neon, plano Free |
| RabbitMQ | CloudAMQP, plano Little Lemur |

O Render desliga o serviço grátis depois de 15 minutos sem acesso, e a visita seguinte espera ele subir.

## Publicação

1. Crie um projeto no Neon, em uma região do leste dos EUA.
2. Crie uma instância Little Lemur no CloudAMQP, na mesma região.
3. No Render, use New > Blueprint e escolha este repositório. O `render.yaml` já define o serviço.
4. Preencha as variáveis que o Render pedir:

| Variável | Valor |
|---|---|
| `DB_URL` | `jdbc:postgresql://HOST/BANCO?sslmode=require`, sem usuário nem senha |
| `DB_USERNAME` | usuário do Neon |
| `DB_PASSWORD` | senha do Neon |
| `RABBITMQ_URL` | URL `amqps://` do CloudAMQP |

O Render gera `JWT_SECRET` e `WEBHOOK_SECRET`.

## Limitações

- O webhook de pagamento exige `WEBHOOK_SECRET`, então o visitante não confirma pagamentos.
- Dez senhas erradas na conta de teste bloqueiam o login dela por 15 minutos. Dá para criar outra conta em `POST /auth/register`.
