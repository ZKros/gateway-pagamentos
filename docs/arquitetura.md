# Arquitetura

```mermaid
flowchart LR
  front[Front] --> api[API]
  loja[Loja] --> api
  api <--> redis[(Redis)]
  api <--> pg[(PostgreSQL)]
  api -- cobranca.criada --> kafka{{Kafka}}
  kafka --> proc[Processador]
  proc -- cobranca.resultado --> kafka
  kafka --> api
  api -- cobranca.concluida --> kafka
  kafka --> notif[Notificador]
  notif <--> pg
  notif -- webhook assinado --> loja
```

## O papel de cada peça

| Peça | Guarda | Se cair |
| --- | --- | --- |
| PostgreSQL | Cobranças, histórico e outbox. É a fonte da verdade. | A API não atende. |
| Kafka | Eventos entre os serviços. | A API continua criando cobranças. Elas ficam pendentes e andam quando ele volta. |
| Notificador | Nada: a fila de avisos fica no PostgreSQL. | As cobranças seguem. Os avisos saem quando ele volta. |
| Redis | Limite de requisições e respostas de repetição. | A API fica mais lenta e sem limite de requisições. Nada se perde nem se duplica. |

## Decisões

| Problema | Solução |
| --- | --- |
| A loja repete o pedido porque a conexão caiu | `Idempotency-Key` obrigatória. O Redis responde rápido, mas quem garante é um `UNIQUE` no PostgreSQL. |
| A API cai entre gravar a cobrança e avisar o Kafka | **Outbox:** o evento é gravado na mesma transação da cobrança e publicado depois. |
| O Kafka entrega a mesma mensagem duas vezes | A cobrança só sai de `PENDENTE` uma vez, e a decisão do processador depende só do valor. |
| Mensagem que sempre falha trava a fila | Repetição com espera crescente e, depois, um tópico `-dlt`. Mensagem ilegível vai direto. |
| Várias instâncias da API publicando fora de ordem | Uma trava no PostgreSQL deixa só uma publicar por vez, e a chave da mensagem é o ID da cobrança. |
| A loja está fora do ar | Até 6 tentativas, com esperas de 1 min, 5 min, 30 min, 2 h e 12 h. A fila é uma tabela, porque o Kafka não agenda mensagens. |
| Uma loja lenta segura as outras | O consumidor do Kafka só grava o aviso. O envio é à parte, com até 50 ao mesmo tempo e 10 s para cada. |
| O notificador cai no meio de um envio | Cada aviso é reservado por tempo limitado. A reserva vence e ele é enviado de novo, com o mesmo ID. |
| A loja precisa saber que o aviso é verdadeiro | Assinatura HMAC-SHA256 do horário e do corpo. |
| A loja cadastra uma URL que aponta para a rede interna (SSRF) | O IP é conferido no momento da conexão, redirecionamentos não são seguidos e o motivo da falha é genérico. |
| Vazamento do banco expõe as chaves das lojas | Só o SHA-256 da chave é gravado. |

## Limites conhecidos

- Os pagamentos são simulados: não há Pix nem cartão de verdade, e a API não recebe número de cartão.
- O segredo do webhook fica em texto no banco, porque é preciso dele para assinar. Em produção, seria cifrado com uma chave externa.
- A API e o notificador compartilham o mesmo banco: é mais simples, mas os dois dependem das mesmas tabelas (`back/banco`).
- Muitos avisos para lojas lentas ainda podem ocupar os 50 envios simultâneos: não há cota por loja.
- As linhas já publicadas do outbox ainda não são apagadas.
- As mensagens no `-dlt` precisam ser vistas à mão, pela interface do Kafka.
- O Kafka tem um nó só. Em produção seriam pelo menos três.

## Próximas etapas

1. **Livro-caixa:** consome os resultados e mantém o saldo da loja em partidas dobradas.
2. **Loja de exemplo:** hoje só recebe os webhooks; falta uma vitrine que crie as cobranças.
3. **Observabilidade:** Prometheus e Grafana em um perfil do Compose.
