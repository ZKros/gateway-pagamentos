package dev.zkros.gateway.webhook;

import dev.zkros.gateway.comum.UrlDeWebhook;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WebhookService {

	/** O segredo só vem na criação. Quem perdeu remove o webhook e cadastra de novo. */
	public record Webhook(String url, String segredo) {
	}

	private final SecureRandom aleatorio = new SecureRandom();
	private final WebhookRepository webhooks;
	private final Set<String> hostsInternos;

	WebhookService(WebhookRepository webhooks, @Value("${gateway.webhook.hosts-internos}") Set<String> hostsInternos) {
		this.webhooks = webhooks;
		this.hostsInternos = hostsInternos;
	}

	public Webhook buscar(UUID lojaId) {
		return webhooks.url(lojaId).map(url -> new Webhook(url, null))
				.orElseThrow(() -> new WebhookNaoEncontradoException("Nenhum webhook cadastrado."));
	}

	@Transactional
	public Webhook salvar(UUID lojaId, String url) {
		UrlDeWebhook.validar(url, hostsInternos);
		var segredo = novoSegredo();
		if (webhooks.criarSeNaoExistir(lojaId, url, segredo)) {
			return new Webhook(url, segredo);
		}
		webhooks.trocarUrl(lojaId, url);
		return new Webhook(url, null);
	}

	@Transactional
	public void remover(UUID lojaId) {
		webhooks.remover(lojaId);
	}

	public List<Entrega> entregas(UUID lojaId, int limite) {
		return webhooks.entregas(lojaId, limite);
	}

	public void reenviar(UUID lojaId, UUID entregaId) {
		if (!webhooks.reenviar(lojaId, entregaId)) {
			throw new WebhookNaoEncontradoException("Não há notificação com este ID para reenviar.");
		}
	}

	private String novoSegredo() {
		var bytes = new byte[32];
		aleatorio.nextBytes(bytes);
		return "whsec_" + HexFormat.of().formatHex(bytes);
	}
}
