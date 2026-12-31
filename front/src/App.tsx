import { useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { Cobrancas } from './pages/Cobrancas';
import { Entrada } from './pages/Entrada';
import { Extrato } from './pages/Extrato';
import { Webhook } from './pages/Webhook';

const GUARDADA = 'gateway.chave';

export function App() {
  // sessionStorage: a chave some quando a aba fecha.
  const [chave, setChave] = useState(() => sessionStorage.getItem(GUARDADA));
  const cliente = useQueryClient();

  function entrar(nova: string) {
    sessionStorage.setItem(GUARDADA, nova);
    setChave(nova);
  }

  function sair() {
    sessionStorage.removeItem(GUARDADA);
    cliente.clear();
    setChave(null);
  }

  return chave ? <Painel chave={chave} sair={sair} /> : <Entrada entrar={entrar} />;
}

const PAGINAS = { cobrancas: 'Cobranças', extrato: 'Extrato', webhook: 'Webhook' };

function Painel({ chave, sair }: { chave: string; sair: () => void }) {
  const [pagina, setPagina] = useState<keyof typeof PAGINAS>('cobrancas');
  return (
    <div className="mx-auto max-w-5xl px-4 py-8">
      <header className="flex items-baseline justify-between gap-4">
        <nav className="flex flex-wrap gap-x-6 gap-y-1">
          {Object.entries(PAGINAS).map(([id, nome]) => (
            <button
              key={id}
              onClick={() => setPagina(id as keyof typeof PAGINAS)}
              aria-current={pagina === id ? 'page' : undefined}
              className="text-xl text-stone-600 aria-[current]:font-semibold aria-[current]:text-stone-900"
            >
              {nome}
            </button>
          ))}
        </nav>
        <button onClick={sair} className="link">Sair</button>
      </header>
      {pagina === 'cobrancas' && <Cobrancas chave={chave} />}
      {pagina === 'extrato' && <Extrato chave={chave} />}
      {pagina === 'webhook' && <Webhook chave={chave} />}
    </div>
  );
}
