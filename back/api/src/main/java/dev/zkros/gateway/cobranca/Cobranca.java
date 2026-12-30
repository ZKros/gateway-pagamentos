package dev.zkros.gateway.cobranca;

import java.time.Instant;
import java.util.UUID;

public record Cobranca(UUID id, long valorCentavos, MetodoPagamento metodo, String descricao, StatusCobranca status,
		String motivo, Instant criadaEm, Instant atualizadaEm) {

	/** Como era ao ser criada: a repetição devolve a mesma resposta, venha ela do Redis ou do banco. */
	Cobranca comoCriada() {
		return new Cobranca(id, valorCentavos, metodo, descricao, StatusCobranca.PENDENTE, null, criadaEm, criadaEm);
	}
}
