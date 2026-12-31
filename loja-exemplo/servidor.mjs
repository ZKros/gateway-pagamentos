// Loja fictícia que vende usando o gateway: cria as cobranças pela API e confirma os pedidos pelo webhook.
import { criarApp } from './src/app.mjs';
import { criarGateway } from './src/gateway.mjs';

function exigir(nome) {
  const valor = process.env[nome];
  if (!valor) throw new Error(`Defina ${nome}`);
  return valor;
}

const servidor = criarApp({
  gateway: criarGateway({ url: exigir('GATEWAY_URL'), chave: exigir('GATEWAY_CHAVE') }),
  segredoDoWebhook: exigir('WEBHOOK_SEGREDO'),
});

servidor.listen(3000);
process.on('SIGTERM', () => servidor.close(() => process.exit(0)));
