package dev.zkros.gateway.cobranca;

/** Resposta original de uma criação, com o hash do pedido que a gerou. */
record RespostaGuardada(String hashRequisicao, Cobranca cobranca) {
}
