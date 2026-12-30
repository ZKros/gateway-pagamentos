package dev.zkros.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

class WebhookTest extends ApiTestBase {

	private static final String URL = "{\"url\": \"https://loja.exemplo.com/webhook\"}";

	@Autowired
	JdbcClient jdbc;

	@Test
	void mostraOSegredoSoNaCriacao() throws Exception {
		assertThat(ler("/v1/webhook", chaveDaLoja).statusCode()).isEqualTo(404);

		assertThat(json(enviar("PUT", "/v1/webhook", URL)).get("segredo").asString()).startsWith("whsec_").hasSize(70);

		assertThat(json(enviar("PUT", "/v1/webhook", URL)).get("segredo").isNull()).isTrue();
		var lido = json(ler("/v1/webhook", chaveDaLoja));
		assertThat(lido.get("url").asString()).isEqualTo("https://loja.exemplo.com/webhook");
		assertThat(lido.get("segredo").isNull()).isTrue();
		assertThat(ler("/v1/webhook", novaLoja()).statusCode()).isEqualTo(404);
	}

	@ParameterizedTest
	@ValueSource(strings = {"", "loja.com", "http://loja.com", "ftp://loja.com", "file:///etc/passwd", "https://",
			"https://usuario:senha@loja.com", "https://loja.com/#a", "https://loja .com"})
	void recusaUrlInvalida(String url) throws Exception {
		assertThat(enviar("PUT", "/v1/webhook", "{\"url\": \"" + url + "\"}").statusCode()).isEqualTo(400);
		assertThat(enviar("PUT", "/v1/webhook", "{}").statusCode()).isEqualTo(400);
	}

	@Test
	void reenviaSoOQueEDaLojaENaoFoiEntregue() throws Exception {
		enviar("PUT", "/v1/webhook", URL);
		var falhou = entrega("FALHOU");
		var entregue = entrega("ENTREGUE");
		var dona = chaveDaLoja;

		chaveDaLoja = novaLoja();
		enviar("PUT", "/v1/webhook", URL);
		assertThat(reenviar(falhou)).isEqualTo(404);
		assertThat(json(ler("/v1/webhook/entregas", chaveDaLoja)).size()).isZero();

		chaveDaLoja = dona;
		assertThat(reenviar(entregue)).isEqualTo(404);
		assertThat(reenviar(falhou)).isEqualTo(202);
		assertThat(status(falhou)).isEqualTo("PENDENTE");
		assertThat(json(ler("/v1/webhook/entregas", chaveDaLoja)).size()).isEqualTo(2);
	}

	@Test
	void removerEncerraOQueEstavaPendente() throws Exception {
		enviar("PUT", "/v1/webhook", URL);
		var pendente = entrega("PENDENTE");

		assertThat(enviar("DELETE", "/v1/webhook", "").statusCode()).isEqualTo(204);

		assertThat(status(pendente)).isEqualTo("FALHOU");
		assertThat(reenviar(pendente)).isEqualTo(404);
	}

	private int reenviar(UUID id) throws Exception {
		return enviar("POST", "/v1/webhook/entregas/" + id + "/reenviar", "").statusCode();
	}

	private String status(UUID id) {
		return jdbc.sql("SELECT status FROM entregas WHERE id = ?").param(id).query(String.class).single();
	}

	private UUID entrega(String status) throws Exception {
		var cobranca = json(criar(UUID.randomUUID().toString(), corpo(1000))).get("id").asString();
		var id = UUID.randomUUID();
		jdbc.sql("""
				INSERT INTO entregas (id, loja_id, cobranca_id, tipo, corpo, status)
				SELECT ?, loja_id, id, 'cobranca.aprovada', '{}', ? FROM cobrancas WHERE id = ?
				""").params(id, status, UUID.fromString(cobranca)).update();
		return id;
	}
}
