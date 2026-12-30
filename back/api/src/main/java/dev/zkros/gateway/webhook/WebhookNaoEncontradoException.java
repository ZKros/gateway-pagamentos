package dev.zkros.gateway.webhook;

public class WebhookNaoEncontradoException extends RuntimeException {

	WebhookNaoEncontradoException(String mensagem) {
		super(mensagem);
	}
}
