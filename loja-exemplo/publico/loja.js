import { buscarCatalogo, buscarPedido, comprar } from './api.js';
import { abrirPagamento } from './pagamento.js';
import { mostrarPedido } from './pedido.js';
import { mostrarVitrine } from './vitrine.js';

const ESPERA_MS = 1000;
const tela = document.getElementById('tela');
/** Muda a cada navegação, para uma tela antiga não escrever por cima da nova. */
let visita = 0;

const esperar = (ms) => new Promise((pronto) => setTimeout(pronto, ms));

function avisar(mensagem) {
  const texto = document.createElement('p');
  texto.setAttribute('role', 'alert');
  texto.textContent = mensagem;
  tela.replaceChildren(texto);
}

async function vitrine(atual) {
  const catalogo = await buscarCatalogo();
  if (atual !== visita) return;
  mostrarVitrine(tela, catalogo, (produto) =>
    abrirPagamento(produto, async (compra) => {
      const pedido = await comprar(compra);
      location.hash = `#/pedido/${pedido.id}`;
    }),
  );
}

/** Consulta a própria loja até o webhook chegar. O navegador nunca fala com o gateway. */
async function acompanhar(id, atual) {
  let falhas = 0;
  while (atual === visita) {
    try {
      const pedido = await buscarPedido(id);
      if (atual !== visita) return;
      mostrarPedido(tela, pedido);
      if (pedido.situacao !== 'AGUARDANDO') return;
      falhas = 0;
    } catch (erro) {
      // Uma queda rápida da loja não deve apagar o pedido da tela.
      if (erro.status === 404 || ++falhas >= 5) throw erro;
    }
    await esperar(ESPERA_MS);
  }
}

async function navegar() {
  const atual = ++visita;
  const id = /^#\/pedido\/([0-9a-f-]{36})$/.exec(location.hash)?.[1];
  try {
    await (id ? acompanhar(id, atual) : vitrine(atual));
  } catch (erro) {
    if (atual === visita) avisar(erro.message);
  }
}

addEventListener('hashchange', () => {
  navegar();
  scrollTo(0, 0);
  tela.focus();
});
navegar();
