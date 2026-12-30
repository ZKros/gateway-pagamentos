package dev.zkros.gateway.comum;

import java.time.Instant;
import java.util.UUID;

public record CobrancaCriada(UUID cobrancaId, UUID lojaId, long valorCentavos, String metodo, Instant ocorridoEm) {
}
