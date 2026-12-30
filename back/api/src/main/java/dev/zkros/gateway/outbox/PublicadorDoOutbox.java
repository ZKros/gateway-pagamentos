package dev.zkros.gateway.outbox;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Entrega "pelo menos uma vez": se cair depois de publicar e antes de marcar, publica de novo.
 * Por isso os consumidores são idempotentes.
 */
@Component
class PublicadorDoOutbox {

	private static final Logger log = LoggerFactory.getLogger(PublicadorDoOutbox.class);
	private static final int LOTE = 100;

	private final Outbox outbox;
	private final KafkaTemplate<String, String> kafka;
	private final TransactionTemplate transacao;

	PublicadorDoOutbox(Outbox outbox, KafkaTemplate<String, String> kafka, TransactionTemplate transacao) {
		this.outbox = outbox;
		this.kafka = kafka;
		this.transacao = transacao;
	}

	@Scheduled(fixedDelayString = "${gateway.outbox.intervalo-ms}")
	void publicar() {
		try {
			transacao.executeWithoutResult(status -> publicarLote());
		} catch (RuntimeException e) {
			log.warn("Eventos seguem no outbox para a próxima tentativa: {}", e.getMessage());
		}
	}

	private void publicarLote() {
		if (!outbox.assumirPublicacao()) {
			return;
		}
		var lote = outbox.pendentes(LOTE);
		if (lote.isEmpty()) {
			return;
		}
		var envios = lote.stream()
				.map(m -> kafka.send(m.topico(), m.chave(), m.conteudo()))
				.toArray(CompletableFuture[]::new);
		CompletableFuture.allOf(envios).orTimeout(10, TimeUnit.SECONDS).join();
		outbox.marcarPublicadas(lote.stream().map(Outbox.Mensagem::id).toList());
	}
}
