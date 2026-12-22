# Spring E-Commerce API

![E-commerce API](docs/capa.jpg)

<p align="center">
  <a href="https://www.eovitu.com.br"><img src="docs/readme/portfolio.svg" height="44" alt="Portfólio"></a>
  <a href="https://www.linkedin.com/in/eovitu"><img src="docs/readme/linkedin.svg" height="44" alt="LinkedIn"></a>
</p>

[![CI](https://github.com/eovitu/spring-ecommerce-api/actions/workflows/ci.yml/badge.svg)](https://github.com/eovitu/spring-ecommerce-api/actions/workflows/ci.yml)

API REST de e-commerce com catálogo, pedidos, reserva de estoque e pagamentos simulados.
É um projeto de estudo: nenhum pagamento real é processado.

**Demo:** [abrir o Swagger](https://ecommerce-api-demo-d0po.onrender.com/swagger-ui/index.html). O servidor é gratuito e dorme quando ninguém usa,
então a primeira abertura pode levar alguns minutos. Para entrar, use `demo@example.com` e `Demo@2026`.

**Stack:** Java 21, Spring Boot, Spring Security com JWT, PostgreSQL 16, Flyway, RabbitMQ,
Docker Compose, JUnit e Testcontainers.

<p align="center">
  <img src="docs/readme/1.svg" width="270" alt="15 minutos de estoque reservado a cada pedido">
  <img src="docs/readme/2.svg" width="270" alt="159 testes, parte deles em PostgreSQL real">
  <img src="docs/readme/3.svg" width="270" alt="10 senhas erradas e o login trava">
</p>

## Problemas que o projeto resolve

- **Dois clientes disputando o mesmo produto.** O checkout reserva o estoque por 15 minutos.
  Há [teste de concorrência](src/test/java/com/e/commerce/integration/InventoryConcurrencyPostgresTest.java)
  em um PostgreSQL real.
- **Pagamento repetido.** `POST /payments` reaproveita a intenção de pagamento que já existe para o pedido.
- **Evento perdido entre o banco e a fila.** Os eventos de expiração são gravados em uma outbox e só são
  marcados como publicados depois da confirmação do RabbitMQ. A entrega é pelo menos uma vez.
- **Token válido depois do logout.** O JWT carrega a versão da sessão. Logout e troca de senha revogam os tokens anteriores.
- **Força bruta no login.** Na décima falha em 15 minutos, por IP ou por conta, a API bloqueia novas tentativas e responde 429.

## Como executar

Você precisa de Docker.

1. Copie `.env.example` para `.env`.
2. Preencha `DB_PASSWORD`, `RABBITMQ_PASSWORD`, `JWT_SECRET` e `WEBHOOK_SECRET`.
   Para o `JWT_SECRET`, use a saída de `openssl rand -base64 32`.
   Para ter um ADMIN (necessário para cadastrar produtos e repor estoque), preencha também
   `ADMIN_EMAIL` e `ADMIN_PASSWORD`. A senha precisa ter de 8 caracteres a 72 bytes, com uma maiúscula,
   um número e um destes: `!@#$%^&*`. O ADMIN é criado na inicialização só se ainda não existir nenhum.
3. Suba a aplicação:

```sh
docker compose up --build
```

A API responde em `http://localhost:8080`.

## Endpoints

| Rota | Métodos | O que faz |
| --- | --- | --- |
| `/auth/register`, `/auth/login`, `/auth/logout` | POST | Cadastro, login e revogação das sessões |
| `/api/v1/products` | GET, POST, PUT, DELETE | Catálogo de produtos |
| `/api/v1/products/{id}/stock` | POST | Reposição de estoque (ADMIN), com corpo `{"quantity": 10}` |
| `/api/v1/categories` | GET, POST, PUT, DELETE | Categorias |
| `/api/v1/users` | GET, POST, PUT, DELETE | Usuários |
| `/orders` | GET, POST | Pedidos e reserva de estoque |
| `/payments` | GET, POST | Intenções de pagamento |
| `/webhooks/payments` | POST | Confirmação simulada de pagamento |

A leitura de produtos e categorias é pública. Alterar o catálogo exige o papel ADMIN.
A documentação OpenAPI fica em `/swagger-ui/index.html` e exige autenticação.

## Testes

Com Java 21 e Docker em execução:

```sh
./mvnw -B clean verify
```

São 159 testes. Os de integração sobem PostgreSQL com Testcontainers. O CI roda a mesma verificação nos pull requests para `main` e `develop` e nos pushes para `main`, `develop` e `fix/**`.

<details>
<summary><b>Limitações conhecidas</b></summary>

- Produtos novos começam com estoque zero até um ADMIN fazer a reposição. A API só adiciona unidades, não reduz o estoque.
- Não há cache. A listagem de produtos devolve no máximo 100 itens por página; as demais listagens não têm paginação.
- O pagamento é simulado, sem estorno automático.

As decisões de sessão, limite de login e outbox estão nas [notas técnicas](docs/notas-tecnicas.md).

</details>

## Autor

Victor Hugo Araujo: [LinkedIn](https://www.linkedin.com/in/eovitu) · [Portfólio](https://eovitu.com.br)
