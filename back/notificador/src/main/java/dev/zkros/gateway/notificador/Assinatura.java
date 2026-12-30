package dev.zkros.gateway.notificador;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Instant;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Prova para a loja que o aviso veio do gateway. O horário entra na assinatura para a loja poder
 * recusar um aviso antigo que alguém capturou e reenviou.
 */
final class Assinatura {

	static final String CABECALHO = "Gateway-Assinatura";

	private Assinatura() {
	}

	static String gerar(String segredo, String corpo, Instant agora) {
		var horario = agora.getEpochSecond();
		return "t=" + horario + ",v1=" + hmac(segredo, horario + "." + corpo);
	}

	private static String hmac(String segredo, String texto) {
		try {
			var mac = Mac.getInstance("HmacSHA256");
			mac.init(new SecretKeySpec(segredo.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
			return HexFormat.of().formatHex(mac.doFinal(texto.getBytes(StandardCharsets.UTF_8)));
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException(e);
		}
	}
}
