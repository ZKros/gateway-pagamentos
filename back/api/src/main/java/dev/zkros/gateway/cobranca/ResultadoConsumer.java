package dev.zkros.gateway.cobranca;

import dev.zkros.gateway.comum.CobrancaResultado;
import dev.zkros.gateway.comum.EventoJson;
import dev.zkros.gateway.comum.Topicos;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
class ResultadoConsumer {

	private final CobrancaService servico;
	private final MetricasDeCobranca metricas;

	ResultadoConsumer(CobrancaService servico, MetricasDeCobranca metricas) {
		this.servico = servico;
		this.metricas = metricas;
	}

	@KafkaListener(topics = Topicos.COBRANCA_RESULTADO)
	void receber(String mensagem) {
		// Aqui a transação já foi confirmada: a métrica nunca conta um resultado desfeito.
		servico.registrarResultado(EventoJson.ler(mensagem, CobrancaResultado.class)).ifPresent(metricas::concluida);
	}
}
