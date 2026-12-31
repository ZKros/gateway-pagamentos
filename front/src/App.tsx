import { useQueryClient } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { ErroDaApi, listar } from './api';
import { Cobrancas } from './Cobrancas';
import { Extrato } from './Extrato';
import { Webhook } from './Webhook';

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

function Entrada({ entrar }: { entrar: (chave: string) => void }) {
  const [erro, setErro] = useState('');
  const [enviando, setEnviando] = useState(false);

  async function enviar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault();
    const chave = String(new FormData(evento.currentTarget).get('chave')).trim();
    setErro('');
    setEnviando(true);
    try {
      await listar(chave);
      entrar(chave);
    } catch (e) {
      setErro(e instanceof ErroDaApi ? e.message : 'Não foi possível falar com a API.');
      setEnviando(false);
    }
  }

  return (
    <main className="mx-auto max-w-sm px-4 pt-24">
      <h1 className="text-2xl font-semibold">Gateway de pagamentos</h1>
      <form onSubmit={enviar} className="mt-6 space-y-4">
        <label className="block">
          Chave de API da loja
          <input name="chave" type="password" required autoFocus autoComplete="off" className="campo" />
        </label>
        <p className="text-sm text-stone-600">
          Na demonstração, é o valor de <code>LOJA_DEMO_CHAVE</code> no arquivo <code>.env</code>.
        </p>
        {erro && <p role="alert" className="text-red-700">{erro}</p>}
        <button disabled={enviando} className="botao w-full">{enviando ? 'Entrando…' : 'Entrar'}</button>
      </form>
    </main>
  );
}
