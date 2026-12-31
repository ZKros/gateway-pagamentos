package dev.zkros.gateway.livrocaixa;

import dev.zkros.gateway.comum.CobrancaConcluida;
import dev.zkros.gateway.comum.EventoJson;
import dev.zkros.gateway.comum.Topicos;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Lê os mesmos eventos do notificador, em um grupo próprio: um não atrasa nem esconde mensagens do outro. */
@Component
class ConcluidaConsumer {

	private final LivroCaixa livro;
	private final Tarifas tarifas;

	ConcluidaConsumer(LivroCaixa livro, Tarifas tarifas) {
		this.livro = livro;
		this.tarifas = tarifas;
	}

	@KafkaListener(topics = Topicos.COBRANCA_CONCLUIDA)
	void receber(String mensagem) {
		var c = EventoJson.ler(mensagem, CobrancaConcluida.class);
		// Cobrança recusada não movimenta dinheiro.
		if ("APROVADA".equals(c.status())) {
			livro.registrarVenda(c, tarifas.calcular(c.metodo(), c.valorCentavos()));
		}
	}
}
