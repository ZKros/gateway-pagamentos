import assert from 'node:assert/strict';
import { createHmac, randomBytes, randomUUID } from 'node:crypto';
import { createServer } from 'node:http';
import { after, before, beforeEach, test } from 'node:test';
import { criarApp } from '../src/app.mjs';
import { criarGateway } from '../src/gateway.mjs';

const SEGREDO = 'segredo-de-teste';
const CHAVE = 'chave-secreta-da-loja';

/** Gateway falso, com a mesma regra de idempotência do verdadeiro. */
const gateway = { cobrancas: new Map(), chamadas: [], antesDeResponder: async () => 201 };
let falso, loja, url;

const ouvir = (servidor) => new Promise((pronto) => servidor.listen(0, '127.0.0.1', () => pronto(servidor.address().port)));

before(async () => {
  falso = createServer(async (pedido, resposta) => {
    const corpo = JSON.parse(Buffer.concat(await pedido.toArray()).toString());
    const chave = pedido.headers['idempotency-key'];
    gateway.chamadas.push({ corpo, chave, autorizacao: pedido.headers.authorization });
    if (!gateway.cobrancas.has(chave)) gateway.cobrancas.set(chave, { id: randomUUID(), ...corpo });
    const cobranca = gateway.cobrancas.get(chave);
    resposta.writeHead(await gateway.antesDeResponder(cobranca)).end(JSON.stringify(cobranca));
  });
  const porta = await ouvir(falso);
  loja = criarApp({ gateway: criarGateway({ url: `http://127.0.0.1:${porta}`, chave: CHAVE }), segredoDoWebhook: SEGREDO });
  url = `http://127.0.0.1:${await ouvir(loja)}`;
});

after(() => {
  loja.close();
  falso.close();
});

beforeEach(() => {
  gateway.chamadas.length = 0;
  gateway.antesDeResponder = async () => 201;
});

const novaCompra = (extra) => ({ compra: randomBytes(16).toString('hex'), produto: 'cerrado', metodo: 'PIX', ...extra });

async function comprar(compra) {
  const r = await fetch(`${url}/pedidos`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(compra),
  });
  return { status: r.status, corpo: await r.json() };
}

const pedido = async (id) => (await fetch(`${url}/pedidos/${id}`)).json();

const aviso = (cobrancaId, tipo = 'cobranca.aprovada', motivo = null) =>
  ({ id: randomUUID(), tipo, dados: { id: cobrancaId, motivo } });

async function avisar(conteudo, { segredo = SEGREDO, horario = Math.floor(Date.now() / 1000) } = {}) {
  const corpo = JSON.stringify(conteudo);
  const v1 = createHmac('sha256', segredo).update(`${horario}.${corpo}`).digest('hex');
  const r = await fetch(`${url}/webhook`, { method: 'POST', headers: { 'Gateway-Assinatura': `t=${horario},v1=${v1}` }, body: corpo });
  return r.status;
}

test('o pedido só é confirmado pelo webhook', async () => {
  const { status, corpo } = await comprar(novaCompra());
  assert.equal(status, 201);
  assert.equal(corpo.situacao, 'AGUARDANDO');

  assert.equal(await avisar(aviso(corpo.cobrancaId)), 204);

  const confirmado = await pedido(corpo.id);
  assert.equal(confirmado.situacao, 'APROVADO');
  assert.ok(confirmado.confirmadoEm);
});

test('mostra o motivo da recusa e ignora aviso posterior', async () => {
  const { corpo } = await comprar(novaCompra());
  await avisar(aviso(corpo.cobrancaId, 'cobranca.recusada', 'SALDO_INSUFICIENTE'));
  await avisar(aviso(corpo.cobrancaId, 'cobranca.aprovada'));

  const recusado = await pedido(corpo.id);
  assert.equal(recusado.situacao, 'RECUSADO');
  assert.equal(recusado.motivo, 'SALDO_INSUFICIENTE');
});

test('recusa aviso com assinatura errada, antiga ou ausente', async () => {
  const { corpo } = await comprar(novaCompra());
  const falsificado = aviso(corpo.cobrancaId);

  assert.equal(await avisar(falsificado, { segredo: 'outro' }), 401);
  assert.equal(await avisar(falsificado, { horario: Math.floor(Date.now() / 1000) - 600 }), 401);
  const sem = await fetch(`${url}/webhook`, { method: 'POST', body: JSON.stringify(falsificado) });
  assert.equal(sem.status, 401);

  assert.equal((await pedido(corpo.id)).situacao, 'AGUARDANDO');
});

test('o preço vem do catálogo, e a chave não chega ao navegador', async () => {
  const { corpo } = await comprar(novaCompra({ precoCentavos: 1, valorCentavos: 1 }));

  assert.deepEqual(gateway.chamadas[0].corpo, { valorCentavos: 3800, metodo: 'PIX', descricao: 'Café Cerrado' });
  assert.equal(gateway.chamadas[0].autorizacao, `Bearer ${CHAVE}`);
  assert.ok(!JSON.stringify(corpo).includes(CHAVE));
});

test('repetir depois de uma falha não cobra duas vezes', async () => {
  const compra = novaCompra();
  // O gateway grava a cobrança, mas a resposta se perde.
  gateway.antesDeResponder = async () => 503;
  const falha = await comprar(compra);
  assert.equal(falha.status, 502);
  assert.match(falha.corpo.erro, /não será cobrado duas vezes/);

  gateway.antesDeResponder = async () => 201;
  const primeira = await comprar(compra);
  const segunda = await comprar(compra);

  assert.equal(primeira.status, 201);
  assert.deepEqual(segunda.corpo, primeira.corpo);
  assert.equal(gateway.chamadas.length, 2);
  assert.equal(gateway.chamadas[0].chave, gateway.chamadas[1].chave);
  assert.equal((await comprar({ ...compra, metodo: 'CARTAO' })).status, 409);
});

test('confirma mesmo se o aviso chegar antes da resposta do gateway', async () => {
  gateway.antesDeResponder = async (cobranca) => {
    await avisar(aviso(cobranca.id));
    return 201;
  };
  assert.equal((await comprar(novaCompra())).corpo.situacao, 'APROVADO');
});

test('recusa pedidos inválidos sem chamar o gateway', async () => {
  for (const ruim of [null, [], {}, novaCompra({ produto: 'inexistente' }), novaCompra({ metodo: 'BOLETO' }),
    novaCompra({ compra: 'curta' }), novaCompra({ compra: ['a'.repeat(32)] })]) {
    assert.equal((await comprar(ruim)).status, 400, JSON.stringify(ruim));
  }
  const formulario = await fetch(`${url}/pedidos`, { method: 'POST', body: JSON.stringify(novaCompra()) });
  assert.equal(formulario.status, 415);
  const enorme = await fetch(`${url}/pedidos`, {
    method: 'POST', headers: { 'Content-Type': 'application/json' }, body: 'x'.repeat(70_000) });
  assert.equal(enorme.status, 413);
  assert.equal(gateway.chamadas.length, 0);
});

test('serve a página com cabeçalhos de segurança e nada fora da pasta pública', async () => {
  const pagina = await fetch(url);
  assert.match(await pagina.text(), /Torra Norte/);
  assert.match(pagina.headers.get('content-security-policy'), /default-src 'none'/);
  const catalogo = await (await fetch(`${url}/catalogo`)).json();
  for (const { id } of catalogo) assert.equal((await fetch(`${url}/produtos/${id}.svg`)).status, 200, id);
  for (const caminho of ['/servidor.mjs', '/../servidor.mjs', '/%2e%2e/servidor.mjs', '/src/app.mjs', `/pedidos/${randomUUID()}`]) {
    assert.equal((await fetch(url + caminho)).status, 404, caminho);
  }
});
