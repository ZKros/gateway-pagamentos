// Loja fictícia que recebe os webhooks do gateway. Mostra como conferir a assinatura.
import { createHmac, timingSafeEqual } from 'node:crypto';
import { createServer } from 'node:http';

const SEGREDO = process.env.WEBHOOK_SEGREDO;
const TOLERANCIA_SEGUNDOS = 300;
const TAMANHO_MAXIMO = 64 * 1024;
const GUARDADOS = 100;

if (!SEGREDO) throw new Error('Defina WEBHOOK_SEGREDO');

/** Avisos por ID: o gateway pode repetir um envio, e o mesmo ID só conta uma vez. */
const avisos = new Map();

function assinaturaValida(cabecalho, corpo) {
  const partes = /^t=(\d+),v1=([0-9a-f]{64})$/.exec(cabecalho ?? '');
  if (!partes) return false;
  const [, horario, recebida] = partes;
  if (Math.abs(Date.now() / 1000 - Number(horario)) > TOLERANCIA_SEGUNDOS) return false;
  const esperada = createHmac('sha256', SEGREDO).update(`${horario}.`).update(corpo).digest();
  return timingSafeEqual(esperada, Buffer.from(recebida, 'hex'));
}

async function lerCorpo(pedido) {
  const partes = [];
  let tamanho = 0;
  for await (const parte of pedido) {
    tamanho += parte.length;
    if (tamanho > TAMANHO_MAXIMO) return null;
    partes.push(parte);
  }
  return Buffer.concat(partes);
}

async function receber(pedido, resposta) {
  const corpo = await lerCorpo(pedido);
  if (!corpo) return resposta.writeHead(413).end();
  // Confere sobre os bytes recebidos, antes de interpretar o JSON.
  if (!assinaturaValida(pedido.headers['gateway-assinatura'], corpo)) return resposta.writeHead(401).end();
  const aviso = JSON.parse(corpo.toString());
  if (!avisos.has(aviso.id)) {
    avisos.set(aviso.id, aviso);
    if (avisos.size > GUARDADOS) avisos.delete(avisos.keys().next().value);
    console.log(aviso.tipo, aviso.dados.id);
  }
  resposta.writeHead(204).end();
}

const escapar = (texto) => String(texto).replace(/[&<>"']/g, (c) => `&#${c.charCodeAt(0)};`);
const reais = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' });

function pagina() {
  const linhas = [...avisos.values()].reverse().map(({ tipo, dados }) => `<tr><td>${escapar(dados.descricao)}</td>
    <td>${reais.format(dados.valorCentavos / 100)}</td><td>${escapar(tipo)}</td></tr>`).join('');
  return `<!DOCTYPE html><html lang="pt-BR"><meta charset="utf-8"><meta http-equiv="refresh" content="3">
<meta name="viewport" content="width=device-width"><title>Loja de exemplo</title>
<style>body{font:16px/1.5 system-ui;max-width:44rem;margin:2rem auto;padding:0 1rem;color:#292524}
table{width:100%;border-collapse:collapse}th,td{text-align:left;padding:.5rem;border-bottom:1px solid #d6d3d1}</style>
<h1>Avisos recebidos</h1>${linhas
    ? `<table><tr><th>Descrição</th><th>Valor</th><th>Evento</th></tr>${linhas}</table>`
    : '<p>Nenhum aviso ainda. Crie uma cobrança no painel do gateway.</p>'}</html>`;
}

const servidor = createServer(async (pedido, resposta) => {
  try {
    const rota = `${pedido.method} ${pedido.url}`;
    if (rota === 'POST /webhook') return await receber(pedido, resposta);
    if (rota === 'GET /') {
      return resposta.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' }).end(pagina());
    }
    if (rota === 'GET /avisos') {
      return resposta.writeHead(200, { 'Content-Type': 'application/json' }).end(JSON.stringify([...avisos.values()]));
    }
    resposta.writeHead(404).end();
  } catch (erro) {
    console.error(erro);
    if (!resposta.headersSent) resposta.writeHead(500);
    resposta.end();
  }
});

servidor.listen(3000);
process.on('SIGTERM', () => servidor.close(() => process.exit(0)));
