import { useState, type FormEvent } from 'react';
import { ErroDaApi, listar } from '../lib/api';

export function Entrada({ entrar }: { entrar: (chave: string) => void }) {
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
