# Segurança

Encontrou uma vulnerabilidade? Não abra uma issue pública: use a aba **Security → Report a vulnerability** deste repositório.

Este é um projeto de demonstração: os pagamentos são simulados, e ele nunca recebe número de cartão nem dados bancários.

## Checklist antes de publicar

Os itens seguem o [checklist comum aos meus projetos](https://github.com/ZKros/.github/blob/main/CHECKLIST-SEGURANCA.md). A cada push, o workflow `Segurança` confere se esta tabela responde a todos eles e procura segredos no histórico do git (gitleaks).

Os itens com 🧪 têm teste automatizado que falha se a proteção quebrar.

| # | Item | Como está atendido |
| --- | --- | --- |
| 1 | Autenticação de verdade | Toda rota exige a chave de API da loja, conferida no servidor. O health check e as métricas ficam em uma porta à parte, fechada para fora da rede do Compose. Uma rota nova já nasce protegida. As chaves não expiram (veja os limites). 🧪 |
| 2 | Chaves de API escondidas | Nenhuma chave no código nem no front. Os segredos vêm do `.env`, que fica fora do git. |
| 3 | Banco protegido | No `compose.yaml`, PostgreSQL, Redis e Kafka só escutam em `127.0.0.1`. O Prometheus não abre porta nenhuma. |
| 4 | HTTPS obrigatório | Os webhooks só vão para `https://`, menos para hosts internos liberados na configuração. O Compose é para uso local, em HTTP; num servidor, o Nginx precisa ficar atrás de TLS. 🧪 |
| 5 | Senhas com hash | Não há senha de usuário. Da chave de API, aleatória e longa, só o SHA-256 é gravado. |
| 6 | Formulários validados no servidor | Bean Validation na cobrança (valor, método e tamanho da descrição) e na `Idempotency-Key`; a URL do webhook tem validação própria. O Nginx limita o corpo a 16 KB. 🧪 |
| 7 | Proteção contra XSS | O React escapa todo conteúdo, sem `dangerouslySetInnerHTML`. A loja de exemplo só escreve texto (`textContent`). CSP `default-src 'self'` no Nginx e `default-src 'none'`, com exceções só para a própria origem, na loja. |
| 8 | Monitoramento de atividade suspeita | Log `seguranca` para chave ausente ou inválida (com o IP) e para excesso de requisições, sem registrar a chave. |
| 9 | Rotas de admin travadas | Não há área de administração. O Grafana é só de leitura, sem usuário nem senha padrão, e só escuta em `127.0.0.1`. Uma loja não vê nem altera cobranças, extrato, webhook ou avisos de outra. 🧪 |
| 10 | Consultas parametrizadas | Só `JdbcClient` com parâmetros. Nenhum SQL é montado com texto vindo de fora. |
| 11 | Variáveis de ambiente conferidas | O Compose não sobe sem as variáveis do `.env`. A API não sobe com a chave ou o segredo de demonstração curtos ou iguais aos do `.env.example`. 🧪 |
| 12 | Rate limiting | 300 requisições por minuto por loja, contadas no Redis. 🧪 |
| 13 | CORS restrito | Nenhuma origem externa é liberada: front e API ficam na mesma origem, pelo Nginx. |
| 14 | Cabeçalhos de segurança | Nginx: CSP com `frame-ancestors 'none'`, `nosniff` e `Referrer-Policy: no-referrer`. API: `nosniff` e `Cache-Control: no-store`. 🧪 (API) |
| 15 | Cookies de sessão protegidos | Não se aplica: não há cookie. A chave vai no cabeçalho `Authorization`. |
| 16 | Proteção CSRF | Não se aplica ao painel: sem cookie, outro site não consegue agir em nome da loja. A loja de exemplo não tem login e só aceita compras em JSON, que outro site não consegue enviar. 🧪 |
| 17 | Link de redefinição de senha que expira | Não se aplica: não há senha de usuário nem redefinição. |
| 18 | Uploads com tipo e tamanho limitados | Não se aplica: não há upload de arquivos. |
| 19 | Preços conferidos no servidor | Quem define o valor é a loja autenticada, como em todo gateway. Na loja de exemplo, o preço vem do catálogo do servidor, nunca do navegador. O servidor confere os limites e recusa a mesma `Idempotency-Key` com outro valor. 🧪 |
| 20 | Debug desligado em produção | Erros sem mensagem interna nem stack trace (Problem Details). O Actuator expõe só `health`, sem detalhes, e as métricas, na porta interna. A interface do Kafka e o Grafana só sobem com perfis à parte. 🧪 |
| 21 | Dependências vulneráveis atualizadas | `npm audit` no CI e Dependabot com alertas e PRs de correção (npm, Gradle e Actions). As do Gradle chegam ao GitHub pelo workflow `dependencias.yml`. |
| 22 | Pacotes sem uso removidos | O front tem só 3 dependências de produção. A loja de exemplo não tem nenhuma. |
| 23 | Busca por arquivos expostos | `.gitignore` cobre `.env`, `build/`, `dist/` e `node_modules/`. A imagem do front leva só o resultado do build. |
| 24 | Histórico do git sem segredos vazados | gitleaks em todo o histórico, a cada push. Secret scanning com push protection ligado no GitHub. |
| 25 | Chaves comprometidas revogadas | Nenhuma chave real foi exposta. Os valores do `.env.example` são só de exemplo, e a API os recusa. |
| 26 | Revisão de segurança | CodeQL (Java, TypeScript e Actions) em todo push, mais esta revisão manual. |
| 27 | Testes das proteções | `CobrancaTest`, `MetricasTest`, `ExtratoTest` e `WebhookTest` (acesso, isolamento entre lojas, validação), `LivroCaixaTest` (lançamento repetido, desequilibrado ou alterado), `LimiteDeRequisicoesTest`, `LojaDemoTest`, `DnsSemRedeInternaTest` `loja.test.mjs` (assinatura, preço, repetição, chave fora do navegador) e `NotificadorTest` (SSRF, redirecionamento, assinatura, prazo). |

## Webhooks

A loja escolhe a URL que o servidor vai chamar, o que abre espaço para SSRF. O notificador confere o IP no momento da conexão e recusa endereços internos, não segue redirecionamentos, limita cada envio a 10 s e mostra só um motivo genérico quando a conexão falha. Cada aviso é assinado com HMAC-SHA256, e o horário faz parte da assinatura.

## Limites conhecidos

- O segredo do webhook fica em texto no banco, porque é preciso dele para assinar. Em produção, seria cifrado com uma chave externa.
- As chaves de API não expiram, e ainda não há rota para trocá-las.
- Tentativas com chave inválida são registradas, mas não limitadas por IP. O que protege é o tamanho da chave.
- Sem o Redis, o limite de requisições deixa de ser aplicado até ele voltar.
- A API, o notificador e o livro-caixa usam o mesmo usuário do PostgreSQL, que é dono do banco.
- Kafka, Redis, Prometheus e as portas de métricas não têm senha: confiam na rede interna do Compose.
