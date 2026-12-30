package dev.zkros.gateway.cobranca;

import java.time.Instant;

public record EventoDaCobranca(StatusCobranca status, Instant ocorridoEm) {
}
