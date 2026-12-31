// Confere se cada gráfico do painel tem dados. Rode logo depois do teste-fumaca.mjs, que cria as cobranças:
// node infra/teste-observabilidade.mjs
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { setTimeout as esperar } from 'node:timers/promises';

const GRAFANA = process.env.GRAFANA_URL ?? 'http://127.0.0.1:8340';
const arquivo = new URL('./grafana/dashboards/gateway.json', import.meta.url);

/** Consulta pelo Grafana, sem login: passa pelo mesmo caminho que os gráficos. */
async function consultar(expr) {
  const resposta = await fetch(`${GRAFANA}/api/ds/query`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      from: 'now-1m',
      to: 'now',
      queries: [{ refId: 'A', datasource: { type: 'prometheus', uid: 'prometheus' }, expr, instant: true }],
    }),
  });
  const corpo = await resposta.json();
  assert.equal(resposta.status, 200, JSON.stringify(corpo));
  // Cada série vem como [horários, valores]. NaN chega como nulo.
  return corpo.results.A.frames.map((f) => f.data.values[1]?.[0]).filter((v) => typeof v === 'number');
}

async function comDados(titulo, expr, aceita = () => true) {
  for (const fim = Date.now() + 60_000; Date.now() < fim; await esperar(1000)) {
    const valores = await consultar(expr);
    if (valores.length > 0 && aceita(valores)) return valores;
  }
  throw new Error(`"${titulo}" ficou sem os dados esperados por 60 s: ${expr}`);
}

const { uid, panels } = JSON.parse(await readFile(arquivo, 'utf8'));
const publicado = await fetch(`${GRAFANA}/api/dashboards/uid/${uid}`);
assert.equal(publicado.status, 200, 'o painel deve abrir sem login');
assert.equal((await publicado.json()).dashboard.panels.length, panels.length);

await comDados('Serviços no ar', 'up', (v) => v.length === 3 && v.every((x) => x === 1));
await Promise.all(panels.flatMap((p) => p.targets.map((t) => comDados(p.title, t.expr))));

// O teste de fumaça aprova e recusa: a taxa fica entre os extremos.
const taxa = panels.find((p) => p.title === 'Taxa de aprovação').targets[0].expr;
await comDados('Taxa de aprovação', taxa, ([v]) => v > 0 && v < 1);

const gravacao = await fetch(`${GRAFANA}/api/dashboards/db`, {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({ dashboard: { title: 'invasor' }, overwrite: true }),
});
assert.ok([401, 403].includes(gravacao.status), 'sem login, o Grafana deve ser só de leitura');

console.log(`Tudo certo: os ${panels.length} gráficos têm dados, e o Grafana é só de leitura.`);
