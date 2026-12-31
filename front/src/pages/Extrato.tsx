import { useQuery } from '@tanstack/react-query';
import { buscarExtrato } from '../lib/api';
import { dataHora } from '../lib/datas';
import { reais } from '../lib/dinheiro';

export function Extrato({ chave }: { chave: string }) {
  const extrato = useQuery({ queryKey: ['extrato'], queryFn: () => buscarExtrato(chave), refetchInterval: 5000 });

  if (extrato.isPending) return <p className="mt-6 text-stone-600">Carregando…</p>;

  return (
    <main className="mt-6 grid items-start gap-8 md:grid-cols-[18rem_1fr]">
      {extrato.error && <p role="alert" className="text-red-700 md:col-span-2">{extrato.error.message}</p>}
      {extrato.data && (
        <>
          <section>
            <h2 className="text-lg font-semibold">Saldo</h2>
            <p className="mt-1 text-3xl tabular-nums">{reais(extrato.data.saldoCentavos)}</p>
            <p className="mt-2 text-sm text-stone-600">
              Soma das cobranças aprovadas, já sem a tarifa do gateway. As recusadas não entram.
            </p>
          </section>
          <section className="min-w-0">
            <h2 className="text-lg font-semibold">Lançamentos</h2>
            {extrato.data.lancamentos.length === 0 && (
              <p className="mt-2 text-stone-600">Nenhum lançamento ainda. Eles aparecem quando uma cobrança é aprovada.</p>
            )}
            <ul className="mt-2 divide-y divide-stone-200">
              {extrato.data.lancamentos.map((l) => (
                <li key={l.id} className="flex items-center gap-4 py-3">
                  <div className="min-w-0 flex-1">
                    <p className="truncate font-medium">{l.descricao}</p>
                    <p className="text-sm text-stone-600">{dataHora.format(new Date(l.ocorridoEm))}</p>
                    <p className="text-sm text-stone-600">
                      {reais(l.valorCentavos)} menos {reais(l.tarifaCentavos)} de tarifa
                    </p>
                  </div>
                  <div className="text-right tabular-nums">
                    <p className="font-medium text-emerald-800">+{reais(l.liquidoCentavos)}</p>
                    <p className="text-sm text-stone-600">Saldo {reais(l.saldoCentavos)}</p>
                  </div>
                </li>
              ))}
            </ul>
          </section>
        </>
      )}
    </main>
  );
}
