package dev.zkros.gateway.cobranca;

import dev.zkros.gateway.comum.CobrancaResultado;
import dev.zkros.gateway.comum.EventoJson;
import dev.zkros.gateway.comum.Topicos;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
class ResultadoConsumer {

	private final CobrancaService servico;

	ResultadoConsumer(CobrancaService servico) {
		this.servico = servico;
	}

	@KafkaListener(topics = Topicos.COBRANCA_RESULTADO)
	void receber(String mensagem) {
		servico.registrarResultado(EventoJson.ler(mensagem, CobrancaResultado.class));
	}
}
