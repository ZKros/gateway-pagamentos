import { createHmac, timingSafeEqual } from 'node:crypto';

const TOLERANCIA_SEGUNDOS = 300;

/** Confere o cabeçalho Gateway-Assinatura: prova que o aviso veio do gateway e que não é um antigo, reenviado. */
export function assinaturaValida(cabecalho, corpo, segredo) {
  const partes = /^t=(\d+),v1=([0-9a-f]{64})$/.exec(cabecalho ?? '');
  if (!partes) return false;
  const [, horario, recebida] = partes;
  if (Math.abs(Date.now() / 1000 - Number(horario)) > TOLERANCIA_SEGUNDOS) return false;
  const esperada = createHmac('sha256', segredo).update(`${horario}.`).update(corpo).digest();
  return timingSafeEqual(esperada, Buffer.from(recebida, 'hex'));
}
