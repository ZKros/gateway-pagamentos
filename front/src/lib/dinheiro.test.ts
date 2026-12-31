import assert from 'node:assert/strict';
import { test } from 'node:test';
import { lerCentavos } from './dinheiro.ts';

test('lê valores em reais sem perder centavos', () => {
  const casos: [string, number | null][] = [
    ['10', 1000],
    ['10,5', 1050],
    ['50,51', 5051],
    ['0,29', 29],
    ['1.234,56', 123456],
    [' 7,00 ', 700],
    ['10.5', null],
    ['1.23,00', null],
    ['10,555', null],
    ['-1', null],
    ['', null],
    ['abc', null],
  ];
  for (const [texto, esperado] of casos) assert.equal(lerCentavos(texto), esperado, texto);
});
