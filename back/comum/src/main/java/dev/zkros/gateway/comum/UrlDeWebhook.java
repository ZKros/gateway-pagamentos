package dev.zkros.gateway.comum;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Set;

/** Confere só a forma da URL. Para onde ela aponta é conferido pelo notificador, a cada conexão. */
public final class UrlDeWebhook {

	private static final int TAMANHO_MAXIMO = 500;

	public static class InvalidaException extends RuntimeException {
		InvalidaException(String mensagem) {
			super(mensagem);
		}
	}

	private UrlDeWebhook() {
	}

	public static void validar(String texto, Set<String> hostsInternos) {
		URI url;
		try {
			url = new URI(texto == null ? "" : texto);
		} catch (URISyntaxException e) {
			throw new InvalidaException("A URL não é válida.");
		}
		if (url.getHost() == null || url.getUserInfo() != null || url.getFragment() != null
				|| texto.length() > TAMANHO_MAXIMO) {
			throw new InvalidaException("A URL não é válida.");
		}
		var internoSemTls = "http".equalsIgnoreCase(url.getScheme()) && hostsInternos.contains(url.getHost());
		if (!"https".equalsIgnoreCase(url.getScheme()) && !internoSemTls) {
			throw new InvalidaException("A URL precisa começar com https://.");
		}
	}
}
