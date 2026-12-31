const TAMANHO_MAXIMO = 64 * 1024;

/** Erro com uma mensagem que pode ser mostrada a quem está comprando. */
export class ErroHttp extends Error {
  constructor(status, mensagem) {
    super(mensagem);
    this.status = status;
  }
}

export async function lerCorpo(pedido) {
  const partes = [];
  let tamanho = 0;
  for await (const parte of pedido) {
    tamanho += parte.length;
    if (tamanho > TAMANHO_MAXIMO) throw new ErroHttp(413, 'Conteúdo grande demais.');
    partes.push(parte);
  }
  return Buffer.concat(partes);
}

export async function lerJson(pedido) {
  // Exigir JSON também impede que um formulário de outro site compre em nome da pessoa.
  if (pedido.headers['content-type'] !== 'application/json') throw new ErroHttp(415, 'Envie JSON.');
  try {
    return JSON.parse((await lerCorpo(pedido)).toString()) ?? undefined;
  } catch (erro) {
    throw erro instanceof ErroHttp ? erro : new ErroHttp(400, 'JSON inválido.');
  }
}

export function responderJson(resposta, status, dados) {
  resposta.writeHead(status, { 'Content-Type': 'application/json', 'Cache-Control': 'no-store' }).end(JSON.stringify(dados));
}
