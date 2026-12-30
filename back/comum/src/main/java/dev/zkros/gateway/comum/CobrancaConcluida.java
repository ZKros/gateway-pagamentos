package dev.zkros.gateway.comum;

import java.time.Instant;
import java.util.UUID;

/** Leva os dados completos: quem consome não precisa consultar a API. */
public record CobrancaConcluida(UUID cobrancaId, UUID lojaId, long valorCentavos, String metodo, String descricao,
		String status, String motivo, Instant criadaEm, Instant concluidaEm) {
}
