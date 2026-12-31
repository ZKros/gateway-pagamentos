import { randomUUID } from 'node:crypto';
import { CATALOGO, METODOS } from './catalogo.mjs';
import { ErroHttp } from './http.mjs';

const GUARDADOS = 200;
const SITUACAO = { 'cobranca.aprovada': 'APROVADO', 'cobranca.recusada': 'RECUSADO' };

/** Tudo fica na memória e some quando a loja reinicia: basta para uma demonstração. */
export function criarLoja(gateway) {
  const pedidos = new Map();
  /** Uma tentativa de compra do navegador leva sempre ao mesmo pedido. */
  const porCompra = new Map();
  /** Por ID: o gateway pode repetir um envio, e o mesmo aviso só conta uma vez. */
  const avisos = new Map();

  function abrirPedido({ compra, produto: produtoId, metodo } = {}) {
    const produto = CATALOGO.find((p) => p.id === produtoId);
    if (typeof compra !== 'string' || !/^[0-9a-f]{32}$/.test(compra) || !produto || !METODOS.includes(metodo)) {
      throw new ErroHttp(400, 'Pedido inválido.');
    }
    const aberto = porCompra.get(compra);
    if (aberto) {
      if (aberto.produto !== produto || aberto.metodo !== metodo) throw new ErroHttp(409, 'Esta compra já tem outro pedido.');
      return aberto;
    }
    const pedido = { id: randomUUID(), compra, produto, metodo, situacao: 'AGUARDANDO', criadoEm: new Date().toISOString() };
    pedidos.set(pedido.id, pedido);
    porCompra.set(compra, pedido);
    if (pedidos.size > GUARDADOS) {
      const antigo = pedidos.values().next().value;
      pedidos.delete(antigo.id);
      porCompra.delete(antigo.compra);
    }
    return pedido;
  }

  function concluir(pedido, aviso) {
    const situacao = SITUACAO[aviso.tipo];
    if (!situacao || pedido.situacao !== 'AGUARDANDO') return;
    Object.assign(pedido, { situacao, motivo: aviso.dados.motivo, avisoId: aviso.id, confirmadoEm: new Date().toISOString() });
  }

  function publico({ id, produto, metodo, situacao, motivo, cobrancaId, avisoId, criadoEm, confirmadoEm }) {
    return { id, produto, metodo, situacao, motivo, cobrancaId, avisoId, criadoEm, confirmadoEm };
  }

  return {
    async comprar(dados) {
      const pedido = abrirPedido(dados);
      if (!pedido.cobrancaId) {
        // O ID do pedido é a chave de idempotência: repetir a compra não cobra duas vezes.
        const cobranca = await gateway.cobrar({
          idempotencia: pedido.id,
          valorCentavos: pedido.produto.precoCentavos,
          metodo: pedido.metodo,
          descricao: pedido.produto.nome,
        });
        pedido.cobrancaId = cobranca.id;
        // O aviso pode ter chegado antes da resposta da API.
        const adiantado = [...avisos.values()].find((a) => a.dados.id === cobranca.id);
        if (adiantado) concluir(pedido, adiantado);
      }
      return publico(pedido);
    },

    pedido(id) {
      const pedido = pedidos.get(id);
      if (!pedido) throw new ErroHttp(404, 'Pedido não encontrado.');
      return publico(pedido);
    },

    /** Só chega aqui com a assinatura conferida. É a única forma de um pedido ser confirmado. */
    receberAviso(aviso) {
      if (avisos.has(aviso.id)) return;
      avisos.set(aviso.id, aviso);
      if (avisos.size > GUARDADOS) avisos.delete(avisos.keys().next().value);
      console.log(aviso.tipo, aviso.dados.id);
      const pedido = [...pedidos.values()].find((p) => p.cobrancaId === aviso.dados.id);
      if (pedido) concluir(pedido, aviso);
    },

    avisos: () => [...avisos.values()],
  };
}
