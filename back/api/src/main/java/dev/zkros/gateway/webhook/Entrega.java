package dev.zkros.gateway.webhook;

import java.time.Instant;
import java.util.UUID;

/** {@code proximaTentativa} só vem preenchida enquanto a entrega está pendente. */
public record Entrega(UUID id, UUID cobrancaId, String tipo, String status, int tentativas, Instant proximaTentativa,
		String ultimoErro, Instant criadaEm, Instant entregueEm) {
}
