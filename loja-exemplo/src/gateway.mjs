import { ErroHttp } from './http.mjs';

const PRAZO_MS = 10_000;

/** Fala com a API do gateway. A chave fica só aqui no servidor, nunca no navegador. */
export function criarGateway({ url, chave }) {
  return {
    async cobrar({ idempotencia, ...cobranca }) {
      try {
        const resposta = await fetch(`${url}/v1/cobrancas`, {
          method: 'POST',
          headers: {
            Authorization: `Bearer ${chave}`,
            'Content-Type': 'application/json',
            'Idempotency-Key': idempotencia,
          },
          body: JSON.stringify(cobranca),
          signal: AbortSignal.timeout(PRAZO_MS),
        });
        if (!resposta.ok) throw new Error(`HTTP ${resposta.status}`);
        return await resposta.json();
      } catch (erro) {
        console.error('Gateway:', erro.message);
        throw new ErroHttp(502, 'O pagamento está fora do ar. Tente de novo: você não será cobrado duas vezes.');
      }
    },
  };
}
