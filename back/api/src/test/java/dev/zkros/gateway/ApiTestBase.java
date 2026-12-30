package dev.zkros.gateway;

import dev.zkros.gateway.apoio.Embutidos;
import dev.zkros.gateway.loja.LojaRepository;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
abstract class ApiTestBase {

	private static final HttpClient HTTP = HttpClient.newHttpClient();
	private static final JsonMapper JSON = new JsonMapper();

	@DynamicPropertySource
	static void propriedades(DynamicPropertyRegistry registro) {
		registro.add("spring.datasource.url", Embutidos::postgres);
		registro.add("spring.datasource.username", () -> "postgres");
		registro.add("spring.datasource.password", () -> "postgres");
		registro.add("spring.kafka.bootstrap-servers", Embutidos::kafka);
		registro.add("spring.data.redis.url", Embutidos::redis);
	}

	@Value("${local.server.port}")
	int porta;

	@Autowired
	LojaRepository lojas;

	/** Cada teste tem a própria loja: nenhum enxerga os dados do outro. */
	String chaveDaLoja;

	@BeforeEach
	void criarLoja() {
		chaveDaLoja = novaLoja();
	}

	String novaLoja() {
		var chave = "chave-" + UUID.randomUUID();
		lojas.criar("Loja de teste", chave);
		return chave;
	}

	HttpResponse<String> criar(String idempotencia, String corpo) throws IOException, InterruptedException {
		return HTTP.send(requisicao("/v1/cobrancas", chaveDaLoja)
				.header("Content-Type", "application/json")
				.header("Idempotency-Key", idempotencia)
				.POST(HttpRequest.BodyPublishers.ofString(corpo)).build(), HttpResponse.BodyHandlers.ofString());
	}

	HttpResponse<String> enviar(String metodo, String caminho, String corpo) throws IOException, InterruptedException {
		return HTTP.send(requisicao(caminho, chaveDaLoja).header("Content-Type", "application/json")
				.method(metodo, HttpRequest.BodyPublishers.ofString(corpo)).build(), HttpResponse.BodyHandlers.ofString());
	}

	HttpResponse<String> ler(String caminho, String chave) throws IOException, InterruptedException {
		return HTTP.send(requisicao(caminho, chave).build(), HttpResponse.BodyHandlers.ofString());
	}

	private HttpRequest.Builder requisicao(String caminho, String chave) {
		var requisicao = HttpRequest.newBuilder(URI.create("http://localhost:" + porta + caminho));
		return chave == null ? requisicao : requisicao.header("Authorization", "Bearer " + chave);
	}

	static JsonNode json(HttpResponse<String> resposta) {
		return JSON.readTree(resposta.body());
	}

	static String corpo(long valorCentavos) {
		return """
				{"valorCentavos": %d, "metodo": "PIX", "descricao": "Pedido 42"}""".formatted(valorCentavos);
	}
}
