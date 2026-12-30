package dev.zkros.gateway.processador;

import dev.zkros.gateway.comum.CobrancaCriada;
import dev.zkros.gateway.comum.EventoJson;
import dev.zkros.gateway.comum.Topicos;
import java.time.Instant;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
class CobrancaConsumer {

	private final KafkaTemplate<String, String> kafka;
	private final long atrasoMs;

	CobrancaConsumer(KafkaTemplate<String, String> kafka, @Value("${processador.atraso-ms}") long atrasoMs) {
		this.kafka = kafka;
		this.atrasoMs = atrasoMs;
	}

	@KafkaListener(topics = Topicos.COBRANCA_CRIADA)
	void receber(String mensagem) throws Exception {
		var cobranca = EventoJson.ler(mensagem, CobrancaCriada.class);
		Thread.sleep(atrasoMs);
		var resultado = Decisor.decidir(cobranca, Instant.now());
		// Espera a confirmação: a mensagem só conta como lida depois que o resultado foi publicado.
		kafka.send(Topicos.COBRANCA_RESULTADO, cobranca.cobrancaId().toString(), EventoJson.escrever(resultado))
				.get(30, TimeUnit.SECONDS);
	}
}
