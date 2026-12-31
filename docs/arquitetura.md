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
  kafka --> livro[Livro-caixa]
  livro --> pg
  notif -- webhook assinado --> loja
  prom[Prometheus] -. métricas .-> api
  prom -. métricas .-> notif
  prom -. lag, pelo exporter .-> kafka
  graf[Grafana] --> prom
```

## O papel de cada peça

| Peça | Guarda | Se cair |
| --- | --- | --- |
| PostgreSQL | Cobranças, histórico e outbox. É a fonte da verdade. | A API não atende. |
| Kafka | Eventos entre os serviços. | A API continua criando cobranças. Elas ficam pendentes e andam quando ele volta. |
| Notificador | Nada: a fila de avisos fica no PostgreSQL. | As cobranças seguem. Os avisos saem quando ele volta. |
| Livro-caixa | Nada: os lançamentos ficam no PostgreSQL. | As cobranças seguem. O extrato se completa quando ele volta. |
| Redis | Limite de requisições e respostas de repetição. | A API fica mais lenta e sem limite de requisições. Nada se perde nem se duplica. |
| Prometheus e Grafana | Métricas de até 7 dias. São opcionais. | Os pagamentos não percebem. Faltam os pontos do período nos gráficos. |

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
| O saldo da loja não pode divergir das vendas | **Partidas dobradas:** cada venda debita o valor cheio e credita a loja e a tarifa. O saldo é a soma das partidas, sem número guardado à parte. |
| Um erro no código estraga o livro-caixa | O PostgreSQL recusa, no commit, lançamento em que débitos e créditos não batem, e recusa alterar ou apagar. |
| O mesmo evento interessa a dois serviços | Cada um lê o tópico em um grupo próprio, no seu ritmo. |
| Um consumidor parado não informa o próprio atraso | O lag é medido no Kafka por um exporter, e não pelos serviços. |
| As métricas não podem contar duas vezes a mesma cobrança | Só contam depois do commit, e só quando a cobrança é criada ou muda de estado. |
| As métricas não podem ficar públicas | Saem por uma porta à parte (8311 na API, 8312 no notificador), que o Compose não abre fora da rede interna. |
| Vazamento do banco expõe as chaves das lojas | Só o SHA-256 da chave é gravado. |

## Limites conhecidos

- Os pagamentos são simulados: não há Pix nem cartão de verdade, e a API não recebe número de cartão.
- O segredo do webhook fica em texto no banco, porque é preciso dele para assinar. Em produção, seria cifrado com uma chave externa.
- A API, o notificador e o livro-caixa compartilham o mesmo banco: é mais simples, mas os três dependem das mesmas tabelas (`back/banco`).
- O saldo soma todos os lançamentos da loja a cada consulta. Com muito volume, seria preciso guardar fechamentos periódicos.
- O livro-caixa só registra vendas: não há estorno nem saque, e as tarifas (0,99% no Pix e 3,99% no cartão) são fictícias.
- Um serviço novo só encontra no Kafka os eventos ainda guardados: 7 dias, por padrão.
- Muitos avisos para lojas lentas ainda podem ocupar os 50 envios simultâneos: não há cota por loja.
- As linhas já publicadas do outbox ainda não são apagadas.
- As mensagens no `-dlt` precisam ser vistas à mão, pela interface do Kafka.
- A loja de exemplo guarda os pedidos na memória: eles somem quando ela reinicia, mas as cobranças continuam no gateway.
- O Kafka tem um nó só. Em produção seriam pelo menos três.
- Não há alertas: os gráficos precisam ser olhados.
- O tempo até o webhook é estimado por faixas: os percentis são aproximados.
- Se um serviço reiniciar, o que ele contou desde a última coleta (até 5 s) fica fora dos gráficos. O extrato e o histórico não dependem disso.
