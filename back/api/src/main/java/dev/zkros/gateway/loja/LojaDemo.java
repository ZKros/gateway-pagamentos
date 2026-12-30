package dev.zkros.gateway.loja;

import dev.zkros.gateway.webhook.WebhookRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
class LojaDemo implements ApplicationRunner {

	private static final int TAMANHO_MINIMO = 24;

	private final LojaRepository lojas;
	private final WebhookRepository webhooks;
	private final String chave;
	private final String webhookUrl;
	private final String webhookSegredo;

	LojaDemo(LojaRepository lojas, WebhookRepository webhooks, @Value("${gateway.loja-demo.chave}") String chave,
			@Value("${gateway.loja-demo.webhook-url}") String webhookUrl,
			@Value("${gateway.loja-demo.webhook-segredo}") String webhookSegredo) {
		this.lojas = lojas;
		this.webhooks = webhooks;
		this.chave = chave;
		this.webhookUrl = webhookUrl;
		this.webhookSegredo = webhookSegredo;
	}

	/** Recusa também os valores do .env.example, que são públicos. */
	private static void exigirForte(String nome, String valor) {
		if (valor.length() < TAMANHO_MINIMO || valor.startsWith("troque-")) {
			throw new IllegalStateException(
					nome + " precisa ser um valor seu, com pelo menos " + TAMANHO_MINIMO + " caracteres");
		}
	}

	@Override
	public void run(ApplicationArguments args) {
		if (chave.isBlank()) {
			return;
		}
		exigirForte("LOJA_DEMO_CHAVE", chave);
		lojas.criar("Loja de demonstração", chave);
		if (!webhookUrl.isBlank() && !webhookSegredo.isBlank()) {
			exigirForte("LOJA_DEMO_WEBHOOK_SEGREDO", webhookSegredo);
			var loja = lojas.porChave(chave).orElseThrow();
			webhooks.criarSeNaoExistir(loja.id(), webhookUrl, webhookSegredo);
		}
	}
}
