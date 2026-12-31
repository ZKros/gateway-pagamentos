import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useRef, useState, type FormEvent } from 'react';
import { criar, detalhar, listar, type Metodo, type NovaCobranca, type Status } from '../lib/api';
import { dataHora } from '../lib/datas';
import { lerCentavos, reais } from '../lib/dinheiro';

const STATUS: Record<Status, { nome: string; cor: string }> = {
  PENDENTE: { nome: 'Pendente', cor: 'bg-amber-100 text-amber-900' },
  APROVADA: { nome: 'Aprovada', cor: 'bg-emerald-100 text-emerald-900' },
  RECUSADA: { nome: 'Recusada', cor: 'bg-red-100 text-red-900' },
};
const METODO: Record<Metodo, string> = { PIX: 'Pix', CARTAO: 'Cartão' };
const MOTIVO: Record<string, string> = {
  SALDO_INSUFICIENTE: 'saldo insuficiente',
  LIMITE_EXCEDIDO: 'acima do limite de R$ 10.000,00',
};

export function Cobrancas({ chave }: { chave: string }) {
  const [aberta, setAberta] = useState<string | null>(null);
  const lista = useQuery({
    queryKey: ['cobrancas'],
    queryFn: () => listar(chave),
    // Consulta mais vezes enquanto houver algo sendo processado.
    refetchInterval: ({ state }) => (state.data?.some((c) => c.status === 'PENDENTE') ? 1000 : 5000),
  });

  return (
    <main className="mt-6 grid items-start gap-8 md:grid-cols-[18rem_1fr]">
      <Formulario chave={chave} />
      <section aria-label="Cobranças criadas" className="min-w-0">
        {lista.error && <p role="alert" className="mb-4 text-red-700">{lista.error.message}</p>}
        {lista.isPending && <p className="text-stone-600">Carregando…</p>}
        {lista.data?.length === 0 && (
          <p className="text-stone-600">Nenhuma cobrança ainda. Crie a primeira no formulário.</p>
        )}
        <ul className="divide-y divide-stone-200">
          {lista.data?.map((c) => (
            <li key={c.id}>
              <button
                onClick={() => setAberta(aberta === c.id ? null : c.id)}
                aria-expanded={aberta === c.id}
                className="flex w-full items-center gap-4 px-2 py-3 text-left hover:bg-stone-100"
              >
                <span className="min-w-0 flex-1">
                  <span className="block truncate font-medium">{c.descricao}</span>
                  <span className="block text-sm text-stone-600">
                    {METODO[c.metodo]}, {dataHora.format(new Date(c.criadaEm))}
                  </span>
                </span>
                <span className="tabular-nums">{reais(c.valorCentavos)}</span>
                <Selo status={c.status} />
              </button>
              {aberta === c.id && <Historico chave={chave} id={c.id} status={c.status} />}
            </li>
          ))}
        </ul>
      </section>
    </main>
  );
}

function Selo({ status }: { status: Status }) {
  const { nome, cor } = STATUS[status];
  return <span className={`w-24 shrink-0 rounded-full py-1 text-center text-sm ${cor}`}>{nome}</span>;
}

function Historico({ chave, id, status }: { chave: string; id: string; status: Status }) {
  // O status faz parte da chave: quando ele muda na lista, o histórico é buscado de novo.
  const detalhe = useQuery({ queryKey: ['cobranca', id, status], queryFn: () => detalhar(chave, id) });
  if (detalhe.error) return <p role="alert" className="px-2 pb-4 text-red-700">{detalhe.error.message}</p>;
  if (!detalhe.data) return <p className="px-2 pb-4 text-sm text-stone-600">Carregando…</p>;

  const { cobranca, eventos } = detalhe.data;
  return (
    <div className="px-2 pb-4 text-sm">
      <ol className="space-y-1">
        {eventos.map((e) => (
          <li key={e.status}>
            <time dateTime={e.ocorridoEm} className="tabular-nums text-stone-600">
              {dataHora.format(new Date(e.ocorridoEm))}
            </time>{' '}
            {STATUS[e.status].nome}
            {e.status === 'RECUSADA' && cobranca.motivo && `: ${MOTIVO[cobranca.motivo] ?? cobranca.motivo}`}
          </li>
        ))}
      </ol>
      <p className="mt-2 break-all text-stone-600">ID {cobranca.id}</p>
    </div>
  );
}

function Formulario({ chave }: { chave: string }) {
  const cliente = useQueryClient();
  const [erroDoValor, setErroDoValor] = useState('');
  // Uma chave por cobrança: se o envio falhar e a pessoa repetir, não cobra duas vezes.
  const tentativa = useRef({ conteudo: '', idempotencia: '' });

  const criacao = useMutation({
    mutationFn: (nova: NovaCobranca) => {
      const conteudo = JSON.stringify(nova);
      if (tentativa.current.conteudo !== conteudo) {
        tentativa.current = { conteudo, idempotencia: novaChave() };
      }
      return criar(chave, tentativa.current.idempotencia, nova);
    },
    onSuccess: () => {
      tentativa.current = { conteudo: '', idempotencia: '' };
      return cliente.invalidateQueries({ queryKey: ['cobrancas'] });
    },
  });

  function enviar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault();
    const formulario = evento.currentTarget;
    const dados = new FormData(formulario);
    const valorCentavos = lerCentavos(String(dados.get('valor')));
    if (!valorCentavos) {
      setErroDoValor('Informe um valor como 49,90.');
      return;
    }
    setErroDoValor('');
    criacao.mutate(
      { valorCentavos, metodo: dados.get('metodo') as Metodo, descricao: String(dados.get('descricao')).trim() },
      { onSuccess: () => formulario.reset() },
    );
  }

  return (
    <form onSubmit={enviar} className="space-y-4">
      <h2 className="text-lg font-semibold">Nova cobrança</h2>
      <label className="block">
        Valor em reais
        <input name="valor" inputMode="decimal" placeholder="49,90" required className="campo"
          aria-invalid={!!erroDoValor} aria-describedby={erroDoValor ? 'erro-valor' : undefined} />
      </label>
      {erroDoValor && <p id="erro-valor" role="alert" className="text-red-700">{erroDoValor}</p>}
      <label className="block">
        Descrição
        <input name="descricao" required maxLength={140} pattern=".*\S.*" className="campo" />
      </label>
      <label className="block">
        Método
        <select name="metodo" className="campo">
          <option value="PIX">Pix</option>
          <option value="CARTAO">Cartão</option>
        </select>
      </label>
      {criacao.error && <p role="alert" className="text-red-700">{criacao.error.message}</p>}
      <button disabled={criacao.isPending} className="botao w-full">
        {criacao.isPending ? 'Criando…' : 'Criar cobrança'}
      </button>
      <p className="text-sm text-stone-600">
        Pagamentos são simulados. Para ver uma recusa, use um valor com 51 centavos ou acima de R$ 10.000,00.
      </p>
    </form>
  );
}

/** crypto.randomUUID só existe em HTTPS e localhost; getRandomValues funciona sempre. */
function novaChave(): string {
  return Array.from(crypto.getRandomValues(new Uint8Array(16)), (b) => b.toString(16).padStart(2, '0')).join('');
}
