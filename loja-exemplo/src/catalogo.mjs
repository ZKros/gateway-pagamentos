export const METODOS = ['PIX', 'CARTAO'];

/** O preço cobrado é sempre o daqui: o navegador só diz qual produto quer. */
export const CATALOGO = [
  { id: 'mantiqueira', nome: 'Café Mantiqueira', detalhe: '250 g, notas de caramelo', precoCentavos: 4200 },
  { id: 'cerrado', nome: 'Café Cerrado', detalhe: '250 g, notas de chocolate', precoCentavos: 3800 },
  { id: 'caparao', nome: 'Café Caparaó', detalhe: '250 g, notas de frutas amarelas', precoCentavos: 4990 },
  { id: 'moedor', nome: 'Moedor manual', detalhe: 'Mós de aço, 30 g por vez', precoCentavos: 18990 },
  { id: 'coador', nome: 'Kit coador', detalhe: 'Suporte, jarra e 40 filtros', precoCentavos: 8951, recusa: 'saldo insuficiente' },
  { id: 'maquina', nome: 'Máquina de espresso', detalhe: 'Dois grupos, uso profissional', precoCentavos: 1290000, recusa: 'valor acima do limite' },
];
