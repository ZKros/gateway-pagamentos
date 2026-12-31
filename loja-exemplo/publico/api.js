async function chamar(caminho, opcoes) {
  const resposta = await fetch(caminho, opcoes).catch(() => {
    throw new Error('Sem conexão com a loja. Tente de novo.');
  });
  const dados = await resposta.json().catch(() => ({}));
  if (!resposta.ok) throw Object.assign(new Error(dados.erro ?? 'Erro na loja.'), { status: resposta.status });
  return dados;
}

export const buscarCatalogo = () => chamar('/catalogo');

export const buscarPedido = (id) => chamar(`/pedidos/${id}`);

export const comprar = (compra) =>
  chamar('/pedidos', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(compra),
  });
