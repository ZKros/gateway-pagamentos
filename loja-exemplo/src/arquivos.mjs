import { readdirSync, readFileSync } from 'node:fs';
import { extname } from 'node:path';

const PASTA = new URL('../publico/', import.meta.url);
const TIPOS = {
  '.html': 'text/html; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.svg': 'image/svg+xml',
};

/** Lê tudo ao subir. Só o que está nesta lista é servido: não há caminho vindo do navegador até o disco. */
export function arquivosPublicos() {
  const arquivos = new Map();
  for (const item of readdirSync(PASTA, { recursive: true, withFileTypes: true })) {
    if (!item.isFile()) continue;
    const pasta = item.parentPath.replaceAll('\\', '/').split('/publico')[1].replace(/^\/|\/$/g, '');
    const caminho = pasta ? `${pasta}/${item.name}` : item.name;
    arquivos.set(`/${caminho}`, { tipo: TIPOS[extname(item.name)], conteudo: readFileSync(new URL(caminho, PASTA)) });
  }
  arquivos.set('/', arquivos.get('/index.html'));
  return arquivos;
}
