package dev.zkros.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.zkros.gateway.comum.CobrancaResultado;
import dev.zkros.gateway.comum.EventoJson;
import dev.zkros.gateway.comum.Topicos;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;

class MetricasTest extends ApiTestBase {

	private static final String CRIADAS = "gateway_cobrancas_criadas_total{metodo=\"PIX\"}";
	private static final String APROVADAS = "gateway_cobrancas_concluidas_total{metodo=\"PIX\",status=\"APROVADA\"}";
	private static final String RECUSADAS = "gateway_cobrancas_concluidas_total{metodo=\"PIX\",status=\"RECUSADA\"}";

	@Value("${local.management.port}")
	int portaInterna;

	@Autowired
	KafkaTemplate<String, String> kafka;

	@Test
	void contaCadaCobrancaUmaVezMesmoComRepeticao() throws Exception {
		var criadas = metrica(CRIADAS);
		var aprovadas = metrica(APROVADAS);
		var recusadas = metrica(RECUSADAS);

		var id = json(criar("contada", corpo(5000))).get("id").asString();
		criar("contada", corpo(5000));
		var marco = json(criar("marco", corpo(5051))).get("id").asString();
		assertThat(metrica(CRIADAS)).isEqualTo(criadas + 2);

		// Todas na mesma partição: quando a última é contada, as anteriores já foram lidas.
		publicar(id, id, true);
		publicar(id, id, true);
		publicar(id, marco, false);
		await().atMost(Duration.ofSeconds(20))
				.untilAsserted(() -> assertThat(metrica(RECUSADAS)).isEqualTo(recusadas + 1));
		assertThat(metrica(APROVADAS)).isEqualTo(aprovadas + 1);
	}

	@Test
	void healthCheckNaoMostraDetalhes() throws Exception {
		var resposta = interna("/actuator/health");

		assertThat(resposta.statusCode()).isEqualTo(200);
		assertThat(json(resposta).has("components")).isFalse();
	}

	@ParameterizedTest
	@ValueSource(strings = {"/actuator/env", "/actuator/heapdump", "/actuator/metrics", "/v1/cobrancas"})
	void aPortaInternaSoTemHealthCheckEMetricas(String caminho) throws Exception {
		assertThat(interna(caminho).statusCode()).isEqualTo(404);
	}

	private void publicar(String chave, String cobranca, boolean aprovada) {
		kafka.send(Topicos.COBRANCA_RESULTADO, chave, EventoJson.escrever(new CobrancaResultado(
				UUID.fromString(cobranca), aprovada, aprovada ? null : "SALDO_INSUFICIENTE", Instant.now()))).join();
	}

	private double metrica(String serie) throws Exception {
		return interna("/actuator/prometheus").body().lines()
				.filter(linha -> linha.startsWith(serie + " "))
				.mapToDouble(linha -> Double.parseDouble(linha.substring(serie.length() + 1)))
				.findFirst().orElseThrow();
	}

	private HttpResponse<String> interna(String caminho) throws Exception {
		try (var http = HttpClient.newHttpClient()) {
			return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + portaInterna + caminho)).build(),
					HttpResponse.BodyHandlers.ofString());
		}
	}
}
