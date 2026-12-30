package dev.zkros.gateway.processador;

import dev.zkros.gateway.comum.CobrancaCriada;
import dev.zkros.gateway.comum.CobrancaResultado;
import java.time.Instant;

/**
 * Faz o papel do banco. A decisão depende só da cobrança: processar a mesma mensagem duas vezes
 * dá o mesmo resultado, e quem testa consegue provocar cada caso pelo valor.
 */
final class Decisor {

	static final long LIMITE_CENTAVOS = 1_000_000;

	private Decisor() {
	}

	static CobrancaResultado decidir(CobrancaCriada cobranca, Instant agora) {
		var motivo = motivoDaRecusa(cobranca.valorCentavos());
		return new CobrancaResultado(cobranca.cobrancaId(), motivo == null, motivo, agora);
	}

	private static String motivoDaRecusa(long valorCentavos) {
		if (valorCentavos > LIMITE_CENTAVOS) {
			return "LIMITE_EXCEDIDO";
		}
		// 51 é o código de "saldo insuficiente" nas redes de cartão.
		return valorCentavos % 100 == 51 ? "SALDO_INSUFICIENTE" : null;
	}
}
