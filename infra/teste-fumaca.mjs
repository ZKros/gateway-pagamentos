// Confere o sistema no ar, passando pelo Nginx: node --env-file=.env infra/teste-fumaca.mjs
import assert from 'node:assert/strict';
import { randomUUID } from 'node:crypto';
import { setTimeout as esperar } from 'node:timers/promises';

const BASE = process.env.BASE_URL ?? 'http://127.0.0.1:8300';
const LOJA = process.env.LOJA_URL ?? 'http://127.0.0.1:8330';
const chave = process.env.LOJA_DEMO_CHAVE;

async function api(caminho, opcoes = {}) {
  const resposta = await fetch(`${BASE}/v1${caminho}`, {
    ...opcoes,
    headers: { ...opcoes.headers, Authorization: `Bearer ${chave}` },
  });
  return { status: resposta.status, corpo: await resposta.json() };
}

function criar(valorCentavos, idempotencia = randomUUID()) {
  return api('/cobrancas', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', 'Idempotency-Key': idempotencia },
    body: JSON.stringify({ valorCentavos, metodo: 'PIX', descricao: 'Teste de fumaça' }),
  });
}

async function resultado(id) {
  for (const fim = Date.now() + 30_000; Date.now() < fim; await esperar(500)) {
    const { corpo } = await api(`/cobrancas/${id}`);
    if (corpo.cobranca.status !== 'PENDENTE') return corpo;
  }
  throw new Error(`Cobrança ${id} continua pendente depois de 30 s`);
}

async function avisosDaLoja(ids) {
  for (const fim = Date.now() + 30_000; Date.now() < fim; await esperar(500)) {
    const avisos = await (await fetch(`${LOJA}/avisos`)).json();
    const meus = avisos.filter((a) => ids.includes(a.dados.id));
    if (meus.length >= ids.length) return meus;
  }
  throw new Error('A loja de exemplo não recebeu os avisos em 30 s');
}

async function comprar(produto) {
  const resposta = await fetch(`${LOJA}/pedidos`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ compra: randomUUID().replaceAll('-', ''), produto, metodo: 'PIX' }),
  });
  assert.equal(resposta.status, 201);
  const { id } = await resposta.json();
  for (const fim = Date.now() + 30_000; Date.now() < fim; await esperar(500)) {
    const pedido = await (await fetch(`${LOJA}/pedidos/${id}`)).json();
    if (pedido.situacao !== 'AGUARDANDO') return pedido;
  }
  throw new Error(`Pedido ${id} não foi confirmado em 30 s`);
}

async function lancamento(id) {
  for (const fim = Date.now() + 30_000; Date.now() < fim; await esperar(500)) {
    const { corpo } = await api('/extrato');
    const achado = corpo.lancamentos.find((l) => l.cobrancaId === id);
    if (achado) return { achado, extrato: corpo };
  }
  throw new Error(`Cobrança ${id} não entrou no extrato em 30 s`);
}

assert.equal((await fetch(`${BASE}/v1/cobrancas`)).status, 401, 'sem chave deve dar 401');

const repetida = randomUUID();
const [aprovada, recusada, primeira] = await Promise.all([criar(5000), criar(5051), criar(700, repetida)]);
for (const r of [aprovada, recusada, primeira]) assert.equal(r.status, 201);

const segunda = await criar(700, repetida);
assert.equal(segunda.status, 200);
assert.deepEqual(segunda.corpo, primeira.corpo);

const [a, r] = await Promise.all([resultado(aprovada.corpo.id), resultado(recusada.corpo.id)]);
assert.equal(a.cobranca.status, 'APROVADA');
assert.equal(r.cobranca.status, 'RECUSADA');
assert.equal(r.cobranca.motivo, 'SALDO_INSUFICIENTE');
assert.deepEqual(a.eventos.map((e) => e.status), ['PENDENTE', 'APROVADA']);

const { achado, extrato } = await lancamento(aprovada.corpo.id);
assert.equal(achado.liquidoCentavos + achado.tarifaCentavos, 5000);
assert.ok(achado.tarifaCentavos > 0, 'a venda deve ter tarifa');
assert.ok(!extrato.lancamentos.some((l) => l.cobrancaId === recusada.corpo.id), 'recusada não entra no extrato');

const avisos = await avisosDaLoja([aprovada.corpo.id, recusada.corpo.id]);
assert.deepEqual(avisos.map((x) => x.tipo).sort(), ['cobranca.aprovada', 'cobranca.recusada']);

const forjado = await fetch(`${LOJA}/webhook`, {
  method: 'POST',
  headers: { 'Gateway-Assinatura': `t=${Math.floor(Date.now() / 1000)},v1=${'0'.repeat(64)}` },
  body: JSON.stringify(avisos[0]),
});
assert.equal(forjado.status, 401, 'a loja deve recusar aviso sem assinatura válida');

const [comprado, negado] = await Promise.all([comprar('cerrado'), comprar('coador')]);
assert.equal(comprado.situacao, 'APROVADO');
assert.equal(negado.situacao, 'RECUSADO');
assert.equal(negado.motivo, 'SALDO_INSUFICIENTE');

console.log('Tudo certo: cobrança aprovada, recusada e repetida, extrato lançado, loja avisada e compras na vitrine.');
