package dev.zkros.gateway.comum;

import java.time.Instant;
import java.util.UUID;

/** {@code motivo} só vem preenchido quando a cobrança foi recusada. */
public record CobrancaResultado(UUID cobrancaId, boolean aprovada, String motivo, Instant ocorridoEm) {
}
