package dev.zkros.gateway.notificador;

import dev.zkros.gateway.comum.CobrancaConcluida;
import dev.zkros.gateway.comum.EventoJson;
import dev.zkros.gateway.comum.Topicos;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Só grava a entrega. O envio é à parte, para uma loja fora do ar não parar a leitura do Kafka. */
@Component
class ConcluidaConsumer {

	/** O que a loja recebe. O {@code id} é o mesmo em todas as tentativas, para ela ignorar repetições. */
	record Aviso(UUID id, String tipo, Instant criadoEm, Dados dados) {
	}

	record Dados(UUID id, long valorCentavos, String metodo, String descricao, String status, String motivo,
			Instant criadaEm, Instant atualizadaEm) {
	}

	private final EntregaRepository entregas;

	ConcluidaConsumer(EntregaRepository entregas) {
		this.entregas = entregas;
	}

	@KafkaListener(topics = Topicos.COBRANCA_CONCLUIDA)
	void receber(String mensagem) {
		var c = EventoJson.ler(mensagem, CobrancaConcluida.class);
		var id = UUID.randomUUID();
		var tipo = "cobranca." + c.status().toLowerCase(Locale.ROOT);
		var aviso = new Aviso(id, tipo, c.concluidaEm(), new Dados(c.cobrancaId(), c.valorCentavos(), c.metodo(),
				c.descricao(), c.status(), c.motivo(), c.criadaEm(), c.concluidaEm()));
		entregas.criar(id, c.lojaId(), c.cobrancaId(), tipo, EventoJson.escrever(aviso));
	}
}
