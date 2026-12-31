import { createServer } from 'node:http';
import { arquivosPublicos } from './arquivos.mjs';
import { assinaturaValida } from './assinatura.mjs';
import { CATALOGO } from './catalogo.mjs';
import { ErroHttp, lerCorpo, lerJson, responderJson } from './http.mjs';
import { criarLoja } from './loja.mjs';

const SEGURANCA = {
  'Content-Security-Policy':
    "default-src 'none'; script-src 'self'; style-src 'self'; img-src 'self'; connect-src 'self'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'",
  'X-Content-Type-Options': 'nosniff',
  'Referrer-Policy': 'no-referrer',
};

export function criarApp({ gateway, segredoDoWebhook }) {
  const loja = criarLoja(gateway);
  const arquivos = arquivosPublicos();

  // Map, e não um objeto: a chave vem do navegador e não pode alcançar nada herdado.
  const rotas = new Map(Object.entries({
    'GET /catalogo': (_, resposta) => responderJson(resposta, 200, CATALOGO),

    'POST /pedidos': async (pedido, resposta) => {
      responderJson(resposta, 201, await loja.comprar(await lerJson(pedido)));
    },

    'POST /webhook': async (pedido, resposta) => {
      // Confere sobre os bytes recebidos, antes de interpretar o JSON.
      const corpo = await lerCorpo(pedido);
      if (!assinaturaValida(pedido.headers['gateway-assinatura'], corpo, segredoDoWebhook)) {
        throw new ErroHttp(401, 'Assinatura inválida.');
      }
      loja.receberAviso(JSON.parse(corpo.toString()));
      resposta.writeHead(204).end();
    },

    'GET /avisos': (_, resposta) => responderJson(resposta, 200, loja.avisos()),
  }));

  async function atender(pedido, resposta) {
    const caminho = pedido.url.split('?')[0];
    const rota = rotas.get(`${pedido.method} ${caminho}`);
    if (typeof rota === 'function') return rota(pedido, resposta);

    if (pedido.method === 'GET') {
      const id = /^\/pedidos\/([0-9a-f-]{36})$/.exec(caminho)?.[1];
      if (id) return responderJson(resposta, 200, loja.pedido(id));
      const arquivo = arquivos.get(caminho);
      if (arquivo) return resposta.writeHead(200, { 'Content-Type': arquivo.tipo }).end(arquivo.conteudo);
    }
    throw new ErroHttp(404, 'Página não encontrada.');
  }

  return createServer(async (pedido, resposta) => {
    for (const [nome, valor] of Object.entries(SEGURANCA)) resposta.setHeader(nome, valor);
    try {
      await atender(pedido, resposta);
    } catch (erro) {
      if (!(erro instanceof ErroHttp)) console.error(erro);
      if (resposta.headersSent) return resposta.end();
      responderJson(resposta, erro.status ?? 500, { erro: erro instanceof ErroHttp ? erro.message : 'Erro na loja.' });
    }
  });
}
