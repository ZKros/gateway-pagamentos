const moeda = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' });
const relogio = new Intl.DateTimeFormat('pt-BR', { timeStyle: 'medium' });

export const reais = (centavos) => moeda.format(centavos / 100);
export const hora = (data) => relogio.format(new Date(data));
export const foto = (produto) => `/produtos/${produto.id}.svg`;
