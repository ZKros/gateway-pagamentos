import { foto, hora, reais } from './formatos.js';

const modelo = document.getElementById('modelo-pedido');
const METODO = { PIX: 'Pix', CARTAO: 'cartão' };
const MOTIVO = { SALDO_INSUFICIENTE: 'saldo insuficiente', LIMITE_EXCEDIDO: 'valor acima do limite' };

const TEXTO = {
  AGUARDANDO: () => ['Confirmando o pagamento…', 'Costuma levar poucos segundos.'],
  APROVADO: () => ['Pagamento aprovado', 'Já estamos separando o seu pedido.'],
  RECUSADO: (p) => ['Pagamento recusado', `Motivo: ${MOTIVO[p.motivo] ?? p.motivo}. Nada foi cobrado.`],
};

function passos(pedido) {
  const lista = [
    [`${hora(pedido.criadoEm)}: a loja criou a cobrança no gateway, com o preço do próprio catálogo.`, pedido.cobrancaId],
  ];
  if (pedido.confirmadoEm) {
    lista.push([`${hora(pedido.confirmadoEm)}: o webhook chegou, a loja conferiu a assinatura e concluiu o pedido.`, pedido.avisoId]);
  } else {
    lista.push(['O gateway está processando. A loja só confirma o pedido quando receber o webhook assinado.']);
  }
  return lista.map(([texto, id]) => {
    const item = document.createElement('li');
    item.textContent = texto;
    if (id) {
      const codigo = document.createElement('code');
      codigo.textContent = id;
      item.append(document.createElement('br'), codigo);
    }
    return item;
  });
}

/** Atualiza a tela no lugar, para não fechar os detalhes nem repetir o anúncio do leitor de tela. */
export function mostrarPedido(tela, pedido) {
  const chave = `${pedido.id} ${pedido.situacao} ${pedido.cobrancaId}`;
  let artigo = tela.querySelector('.pedido');
  if (artigo?.dataset.chave === chave) return;
  if (!artigo || !artigo.dataset.chave.startsWith(pedido.id)) {
    artigo = modelo.content.cloneNode(true).firstElementChild;
    artigo.querySelector('img').src = foto(pedido.produto);
    tela.replaceChildren(artigo);
  }
  artigo.dataset.chave = chave;

  const [titulo, explicacao] = TEXTO[pedido.situacao](pedido);
  document.title = `${titulo} | Torra Norte`;
  artigo.querySelector('h1').textContent = titulo;
  artigo.querySelector('.explicacao').textContent = explicacao;
  artigo.querySelector('.resumo').textContent =
    `${pedido.produto.nome}, ${reais(pedido.produto.precoCentavos)} no ${METODO[pedido.metodo]}`;
  artigo.querySelector('ol').replaceChildren(...passos(pedido));
}
