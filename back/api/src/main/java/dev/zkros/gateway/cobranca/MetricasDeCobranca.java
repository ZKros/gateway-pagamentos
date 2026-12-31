package dev.zkros.gateway.cobranca;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

/** Contadores para o Prometheus. Não levam o ID da loja: cada valor diferente de etiqueta vira uma série nova. */
@Component
class MetricasDeCobranca {

	private static final String CRIADAS = "gateway.cobrancas.criadas";
	private static final String CONCLUIDAS = "gateway.cobrancas.concluidas";

	private final MeterRegistry registro;

	MetricasDeCobranca(MeterRegistry registro) {
		this.registro = registro;
		// Começam em zero: sem isso, o Prometheus não veria a primeira cobrança de cada tipo como um aumento.
		for (var metodo : MetodoPagamento.values()) {
			registro.counter(CRIADAS, "metodo", metodo.name());
			for (var status : new StatusCobranca[] {StatusCobranca.APROVADA, StatusCobranca.RECUSADA}) {
				registro.counter(CONCLUIDAS, "metodo", metodo.name(), "status", status.name());
			}
		}
	}

	void criada(Cobranca c) {
		registro.counter(CRIADAS, "metodo", c.metodo().name()).increment();
	}

	void concluida(Cobranca c) {
		registro.counter(CONCLUIDAS, "metodo", c.metodo().name(), "status", c.status().name()).increment();
	}
}
