/** Lê um valor em reais ("1.234,56", "10", "10,5") e devolve centavos, ou null se não for válido. */
export function lerCentavos(texto: string): number | null {
  const partes = /^(\d{1,3}(?:\.\d{3})+|\d+)(?:,(\d{1,2}))?$/.exec(texto.trim());
  if (!partes) return null;
  const reais = Number(partes[1]!.replaceAll('.', ''));
  return reais * 100 + Number((partes[2] ?? '').padEnd(2, '0'));
}

const formato = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' });

export function reais(centavos: number): string {
  return formato.format(centavos / 100);
}
