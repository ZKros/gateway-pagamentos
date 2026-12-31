export type Metodo = 'PIX' | 'CARTAO';
export type Status = 'PENDENTE' | 'APROVADA' | 'RECUSADA';

export interface Cobranca {
  id: string;
  valorCentavos: number;
  metodo: Metodo;
  descricao: string;
  status: Status;
  motivo: string | null;
  criadaEm: string;
  atualizadaEm: string;
}

export interface Detalhe {
  cobranca: Cobranca;
  eventos: { status: Status; ocorridoEm: string }[];
}

export interface Webhook {
  url: string;
  /** Só vem na criação. */
  segredo: string | null;
}

export interface Entrega {
  id: string;
  cobrancaId: string;
  tipo: string;
  status: 'PENDENTE' | 'ENTREGUE' | 'FALHOU';
  tentativas: number;
  proximaTentativa: string | null;
  ultimoErro: string | null;
  criadaEm: string;
  entregueEm: string | null;
}

export interface Extrato {
  saldoCentavos: number;
  lancamentos: {
    id: number;
    cobrancaId: string;
    descricao: string;
    metodo: Metodo;
    valorCentavos: number;
    tarifaCentavos: number;
    liquidoCentavos: number;
    saldoCentavos: number;
    ocorridoEm: string;
  }[];
}

export type NovaCobranca = Pick<Cobranca, 'valorCentavos' | 'metodo' | 'descricao'>;

export class ErroDaApi extends Error {
  readonly status: number;

  constructor(status: number, mensagem: string) {
    super(mensagem);
    this.status = status;
  }
}

async function chamar<T>(chave: string, caminho: string, opcoes: RequestInit = {}): Promise<T> {
  const resposta = await fetch(`/v1${caminho}`, {
    ...opcoes,
    headers: { ...opcoes.headers, Authorization: `Bearer ${chave}` },
  });
  if (!resposta.ok) {
    const problema = (await resposta.json().catch(() => null)) as { detail?: string } | null;
    throw new ErroDaApi(resposta.status, problema?.detail ?? 'A API não respondeu. Tente de novo.');
  }
  const texto = await resposta.text();
  return (texto ? JSON.parse(texto) : undefined) as T;
}

export const listar = (chave: string) => chamar<Cobranca[]>(chave, '/cobrancas');

export const detalhar = (chave: string, id: string) => chamar<Detalhe>(chave, `/cobrancas/${id}`);

export const criar = (chave: string, idempotencia: string, nova: NovaCobranca) =>
  chamar<Cobranca>(chave, '/cobrancas', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', 'Idempotency-Key': idempotencia },
    body: JSON.stringify(nova),
  });

export const buscarExtrato = (chave: string) => chamar<Extrato>(chave, '/extrato');

export const buscarWebhook = (chave: string) =>
  chamar<Webhook>(chave, '/webhook').catch((erro: unknown) => {
    if (erro instanceof ErroDaApi && erro.status === 404) return null;
    throw erro;
  });

export const salvarWebhook = (chave: string, url: string) =>
  chamar<Webhook>(chave, '/webhook', {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ url }),
  });

export const removerWebhook = (chave: string) => chamar<void>(chave, '/webhook', { method: 'DELETE' });

export const listarEntregas = (chave: string) => chamar<Entrega[]>(chave, '/webhook/entregas');

export const reenviar = (chave: string, id: string) =>
  chamar<void>(chave, `/webhook/entregas/${id}/reenviar`, { method: 'POST' });
