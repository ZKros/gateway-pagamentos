# Gateway de pagamentos

Simulador de gateway de pagamentos: a loja cria uma cobrança, um processador aprova ou recusa, o painel mostra o resultado em segundos, o livro-caixa lança o valor no extrato e a loja recebe um webhook assinado. Continua funcionando quando o Kafka, o Redis ou a própria loja caem, sem perder nem duplicar cobranças.

**Java 25 + Spring Boot 4 · Kafka · Redis · PostgreSQL · React 19 + TypeScript · Docker · Prometheus + Grafana**

![Painel com cobranças aprovadas e recusadas](docs/painel.png)

## Como rodar

Precisa só do Docker.

```bash
cp .env.example .env      # e troque os valores
docker compose up --build --wait
```

| Endereço | O que é |
| --- | --- |
| http://localhost:8300 | Painel. Entre com o valor de `LOJA_DEMO_CHAVE`. |
| http://localhost:8310 | API |
| http://localhost:8330 | Loja de exemplo: compre um produto e veja o pedido ser confirmado |
| http://localhost:8320 | Interface do Kafka, só com `docker compose --profile ferramentas up --wait` |
| http://localhost:8340 | Métricas no Grafana, só com `docker compose --profile observabilidade up --wait` |

Para parar, `docker compose --profile ferramentas --profile observabilidade down`. Com `-v`, apaga também os dados.

## Comprar na loja de exemplo

A loja em http://localhost:8330 usa o gateway como qualquer cliente usaria: o servidor dela cria a cobrança com o preço do próprio catálogo e só confirma o pedido quando recebe o webhook assinado. A chave de API nunca chega ao navegador. Dois produtos são recusados de propósito, para mostrar esse caminho.

![Pedido aprovado, com o que aconteceu por trás](docs/loja.png)

## Usar a API

```bash
curl http://localhost:8310/v1/cobrancas \
  -H "Authorization: Bearer $LOJA_DEMO_CHAVE" \
  -H "Idempotency-Key: pedido-42" \
  -H "Content-Type: application/json" \
  -d '{"valorCentavos": 4990, "metodo": "PIX", "descricao": "Pedido 42"}'
```

Repetir o comando devolve a mesma cobrança. `GET /v1/cobrancas` lista, `GET /v1/cobrancas/{id}` traz o histórico, e `GET /v1/extrato` mostra o saldo.

Valores com 51 centavos são recusados por saldo insuficiente, e acima de R$ 10.000,00, por limite.

## Extrato

Cada cobrança aprovada vira um lançamento em partidas dobradas: o valor cheio de um lado; do outro, o que é da loja e a tarifa do gateway (0,99% no Pix e 3,99% no cartão, fictícias). O PostgreSQL recusa lançamento que não fecha, e nada é alterado depois.

![Extrato com o saldo e os lançamentos](docs/extrato.png)

## Receber os avisos

Cadastre a URL na página **Webhook** do painel ou com `PUT /v1/webhook`. A resposta traz o segredo, que só aparece uma vez. Quando uma cobrança é concluída, a loja recebe:

```
POST /webhook
Gateway-Evento-Id: 0b6f…
Gateway-Assinatura: t=1798669310,v1=5d41…

{"id": "0b6f…", "tipo": "cobranca.aprovada", "criadoEm": "…", "dados": {"id": "…", "valorCentavos": 4990, …}}
```

- **Assinatura:** `v1` é o HMAC-SHA256, com o segredo, de `t` + `.` + corpo. Compare antes de confiar no conteúdo, como em [loja-exemplo/src/assinatura.mjs](loja-exemplo/src/assinatura.mjs).
- **Resposta:** qualquer 2xx em até 10 s confirma. Senão, o aviso é repetido por até 15 horas.
- **Repetições:** o mesmo aviso pode chegar mais de uma vez, sempre com o mesmo `id`.

![Página de webhooks com um aviso esperando nova tentativa](docs/webhook.png)

## Métricas

O perfil `observabilidade` sobe o Prometheus e um painel pronto no Grafana, só de leitura e sem login: cobranças por minuto, taxa de aprovação, tempo até o webhook e atraso (lag) de cada serviço no Kafka.

O atraso é medido no próprio Kafka, então aparece mesmo com o serviço fora do ar. Para ver, pare o processador com `docker compose stop processador`, crie algumas cobranças e ligue de novo com `docker compose start processador`.

![Painel do Grafana durante uma parada do processador](docs/metricas.png)

## Pastas

```
front/              painel em React
back/
  api/              cobranças, autenticação, outbox
  processador/      aprova ou recusa
  notificador/      envia os webhooks, com novas tentativas
  livro-caixa/      lança as vendas em partidas dobradas
  banco/            migrações do PostgreSQL
  comum/            eventos, tópicos e tratamento de erros do Kafka
  testes-apoio/     PostgreSQL, Kafka e Redis embutidos para os testes
loja-exemplo/       loja que vende usando o gateway, em Node sem dependências
  src/              pedidos, API do gateway e webhook
  publico/          páginas da vitrine
  testes/
infra/
  docker/           Dockerfiles e Nginx
  kafka/            criação dos tópicos
  prometheus/       de onde as métricas são coletadas
  grafana/          painel e fonte de dados
docs/               arquitetura e decisões
compose.yaml        sobe tudo
```

As decisões técnicas e os limites conhecidos estão em [docs/arquitetura.md](docs/arquitetura.md).

## Desenvolver

Os testes não precisam de Docker, só de Java 25 e Node 24:

```bash
cd back && ./gradlew test
cd front && npm install && npm test
node --test loja-exemplo/testes/*.test.mjs
```

Com o sistema no ar, `node --env-file=.env infra/teste-fumaca.mjs` confere o caminho completo. Com o perfil `observabilidade`, `node infra/teste-observabilidade.mjs`, logo em seguida, confere se todos os gráficos têm dados. Para mexer na tela com recarga automática, use `npm run dev` em `front/`: ele fala com a API da porta 8310.
