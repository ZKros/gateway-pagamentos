import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import type { FormEvent } from 'react';
import { buscarWebhook, listarEntregas, reenviar, removerWebhook, salvarWebhook, type Entrega } from '../lib/api';
import { dataHora } from '../lib/datas';

const TIPO: Record<string, string> = {
  'cobranca.aprovada': 'Cobrança aprovada',
  'cobranca.recusada': 'Cobrança recusada',
};

export function Webhook({ chave }: { chave: string }) {
  return (
    <main className="mt-6 grid items-start gap-8 md:grid-cols-[18rem_1fr]">
      <Endereco chave={chave} />
      <Entregas chave={chave} />
    </main>
  );
}

function Endereco({ chave }: { chave: string }) {
  const cliente = useQueryClient();
  const webhook = useQuery({ queryKey: ['webhook'], queryFn: () => buscarWebhook(chave) });
  const atualizar = () =>
    Promise.all(['webhook', 'entregas'].map((nome) => cliente.invalidateQueries({ queryKey: [nome] })));
  const salvar = useMutation({ mutationFn: (url: string) => salvarWebhook(chave, url), onSuccess: atualizar });
  const remover = useMutation({
    mutationFn: () => removerWebhook(chave),
    onSuccess: () => {
      salvar.reset();
      return atualizar();
    },
  });

  function enviar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault();
    remover.reset();
    salvar.mutate(String(new FormData(evento.currentTarget).get('url')).trim());
  }

  function confirmarRemocao() {
    if (confirm('Remover o webhook? Os avisos pendentes não serão enviados e o segredo deixará de valer.')) {
      remover.mutate();
    }
  }

  const erro = webhook.error ?? salvar.error ?? remover.error;
  if (webhook.isPending) return <p className="text-stone-600">Carregando…</p>;

  return (
    <section>
      <h2 className="text-lg font-semibold">Endereço da loja</h2>
      <p className="mt-1 text-sm text-stone-600">Recebe um aviso assinado quando uma cobrança é aprovada ou recusada.</p>
      {/* A key recria o campo quando a URL salva muda. */}
      <form key={webhook.data?.url} onSubmit={enviar} className="mt-4 space-y-4">
        <label className="block">
          URL
          <input name="url" required maxLength={500} defaultValue={webhook.data?.url} className="campo"
            placeholder="https://loja.com/webhook" />
        </label>
        {erro && <p role="alert" className="text-red-700">{erro.message}</p>}
        <div className="flex items-center gap-4">
          <button disabled={salvar.isPending} className="botao">Salvar</button>
          {webhook.data && (
            <button type="button" onClick={confirmarRemocao} disabled={remover.isPending} className="link">
              Remover
            </button>
          )}
        </div>
      </form>
      {salvar.data?.segredo && (
        <div role="status" className="mt-4 rounded-md bg-amber-100 p-3 text-sm text-amber-950">
          <p>Guarde o segredo para conferir a assinatura. Ele não aparece de novo.</p>
          <code className="mt-2 block break-all">{salvar.data.segredo}</code>
        </div>
      )}
      {salvar.isSuccess && !salvar.data.segredo && <p role="status" className="mt-4 text-sm">Endereço salvo.</p>}
    </section>
  );
}

function Entregas({ chave }: { chave: string }) {
  const cliente = useQueryClient();
  const entregas = useQuery({
    queryKey: ['entregas'],
    queryFn: () => listarEntregas(chave),
    refetchInterval: 2000,
  });
  const reenvio = useMutation({
    mutationFn: (id: string) => reenviar(chave, id),
    onSettled: () => cliente.invalidateQueries({ queryKey: ['entregas'] }),
  });
  const erro = entregas.error ?? reenvio.error;

  return (
    <section className="min-w-0">
      <h2 className="text-lg font-semibold">Avisos enviados</h2>
      {erro && <p role="alert" className="mt-2 text-red-700">{erro.message}</p>}
      {entregas.data?.length === 0 && (
        <p className="mt-2 text-stone-600">Nenhum aviso ainda. Eles aparecem quando uma cobrança é concluída.</p>
      )}
      <ul className="mt-2 divide-y divide-stone-200">
        {entregas.data?.map((e) => (
          <li key={e.id} className="flex flex-wrap items-center gap-x-4 gap-y-1 py-3">
            <div className="min-w-0 flex-1 basis-64">
              <p className="font-medium">{TIPO[e.tipo] ?? e.tipo}</p>
              <p className="text-sm text-stone-600">{situacao(e)}</p>
              <p className="truncate text-sm text-stone-600">Cobrança {e.cobrancaId}</p>
            </div>
            {e.status !== 'ENTREGUE' && e.tentativas > 0 && (
              <button onClick={() => reenvio.mutate(e.id)} disabled={reenvio.isPending} className="link">
                Tentar agora
              </button>
            )}
            <Selo status={e.status} />
          </li>
        ))}
      </ul>
    </section>
  );
}

function situacao(e: Entrega): string {
  if (e.entregueEm) {
    const quando = dataHora.format(new Date(e.entregueEm));
    return e.tentativas > 1 ? `${quando}, na ${e.tentativas}ª tentativa` : quando;
  }
  if (!e.ultimoErro) return 'Enviando…';
  const proxima = e.proximaTentativa && `. Próxima tentativa: ${dataHora.format(new Date(e.proximaTentativa))}`;
  return `${e.ultimoErro}${proxima ?? ''}`;
}

const SELO: Record<Entrega['status'], { nome: string; cor: string }> = {
  PENDENTE: { nome: 'Pendente', cor: 'bg-amber-100 text-amber-900' },
  ENTREGUE: { nome: 'Entregue', cor: 'bg-emerald-100 text-emerald-900' },
  FALHOU: { nome: 'Falhou', cor: 'bg-red-100 text-red-900' },
};

function Selo({ status }: { status: Entrega['status'] }) {
  const { nome, cor } = SELO[status];
  return <span className={`w-24 shrink-0 rounded-full py-1 text-center text-sm ${cor}`}>{nome}</span>;
}
