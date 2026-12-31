import { reais } from './formatos.js';

const janela = document.getElementById('pagamento');
const formulario = janela.querySelector('form');
const erro = janela.querySelector('.erro');
const pagar = janela.querySelector('[type=submit]');
let enviar;

/** crypto.randomUUID só existe em HTTPS e localhost; getRandomValues funciona sempre. */
const novaCompra = () =>
  Array.from(crypto.getRandomValues(new Uint8Array(16)), (b) => b.toString(16).padStart(2, '0')).join('');

/** Chama aoPagar com os dados da compra e só fecha se ele der certo. */
export function abrirPagamento(produto, aoPagar) {
  // Uma chave por método: repetir depois de uma falha não abre outro pedido.
  const compras = { PIX: novaCompra(), CARTAO: novaCompra() };
  enviar = (metodo) => aoPagar({ compra: compras[metodo], produto: produto.id, metodo });

  formulario.reset();
  erro.textContent = '';
  janela.querySelector('h2').textContent = produto.nome;
  janela.querySelector('.preco').textContent = reais(produto.precoCentavos);
  janela.showModal();
}

formulario.addEventListener('submit', async (evento) => {
  evento.preventDefault();
  if (pagar.disabled) return;
  const metodo = new FormData(formulario).get('metodo');
  erro.textContent = '';
  pagar.disabled = true;
  pagar.textContent = 'Pagando…';
  try {
    await enviar(metodo);
    janela.close();
  } catch (e) {
    erro.textContent = e.message;
  } finally {
    pagar.disabled = false;
    pagar.textContent = 'Pagar';
  }
});

// Com o pagamento a caminho, fechar a janela esconderia o resultado.
janela.addEventListener('cancel', (evento) => {
  if (pagar.disabled) evento.preventDefault();
});
janela.querySelector('.discreto').addEventListener('click', () => {
  if (!pagar.disabled) janela.close();
});
