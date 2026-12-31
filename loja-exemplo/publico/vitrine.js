import { foto, reais } from './formatos.js';

const modelo = document.getElementById('modelo-produto');

function cartao(produto, aoComprar) {
  const item = modelo.content.cloneNode(true);
  item.querySelector('img').src = foto(produto);
  item.querySelector('h2').textContent = produto.nome;
  item.querySelector('.detalhe').textContent = produto.detalhe;
  item.querySelector('.preco').textContent = reais(produto.precoCentavos);
  if (produto.recusa) {
    const recusa = item.querySelector('.recusa');
    recusa.hidden = false;
    recusa.textContent = `Na demonstração, o pagamento é recusado: ${produto.recusa}.`;
  }
  const botao = item.querySelector('button');
  botao.setAttribute('aria-label', `Comprar ${produto.nome}`);
  botao.addEventListener('click', () => aoComprar(produto));
  return item;
}

export function mostrarVitrine(tela, catalogo, aoComprar) {
  document.title = 'Torra Norte, café fresco';
  const lista = document.createElement('ul');
  lista.className = 'produtos';
  lista.append(...catalogo.map((produto) => cartao(produto, aoComprar)));
  tela.replaceChildren(lista);
}
