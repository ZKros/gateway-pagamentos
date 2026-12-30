package dev.zkros.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.zkros.gateway.apoio.Embutidos;
import dev.zkros.gateway.comum.CobrancaCriada;
import dev.zkros.gateway.comum.CobrancaResultado;
import dev.zkros.gateway.comum.EventoJson;
import dev.zkros.gateway.comum.Topicos;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;

class CobrancaTest extends ApiTestBase {

	@Autowired
	KafkaTemplate<String, String> kafka;

	@Autowired
	StringRedisTemplate redis;

	@Autowired
	JdbcClient jdbc;

	@Test
	void publicaOEventoERegistraOResultadoUmaVezSo() throws Exception {
		var criada = criar("pedido-1", corpo(5000));
		assertThat(criada.statusCode()).isEqualTo(201);
		var id = json(criada).get("id").asString();
		assertThat(json(criada).get("status").asString()).isEqualTo("PENDENTE");

		assertThat(Embutidos.mensagens(Topicos.COBRANCA_CRIADA, id, 1)).singleElement()
				.satisfies(m -> assertThat(EventoJson.ler(m, CobrancaCriada.class).valorCentavos()).isEqualTo(5000));

		// O mesmo resultado três vezes e um contrário por último: só o primeiro vale.
		var aprovada = EventoJson.escrever(new CobrancaResultado(UUID.fromString(id), true, null, Instant.now()));
		var recusada = EventoJson.escrever(new CobrancaResultado(UUID.fromString(id), false, "X", Instant.now()));
		for (var mensagem : new String[] {aprovada, aprovada, aprovada, recusada}) {
			kafka.send(Topicos.COBRANCA_RESULTADO, id, mensagem).join();
		}
		// Outra cobrança, na mesma partição, serve de marco: quando ela muda, as anteriores já foram lidas.
		var marco = json(criar("pedido-2", corpo(100))).get("id").asString();
		kafka.send(Topicos.COBRANCA_RESULTADO, id,
				EventoJson.escrever(new CobrancaResultado(UUID.fromString(marco), true, null, Instant.now()))).join();
		await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertThat(
				json(ler("/v1/cobrancas/" + marco, chaveDaLoja)).at("/cobranca/status").asString()).isEqualTo("APROVADA"));

		var detalhe = json(ler("/v1/cobrancas/" + id, chaveDaLoja));
		assertThat(detalhe.at("/cobranca/status").asString()).isEqualTo("APROVADA");
		assertThat(detalhe.get("eventos").size()).isEqualTo(2);
		assertThat(jdbc.sql("SELECT count(*) FROM outbox WHERE chave = ? AND topico = ?")
				.params(id, Topicos.COBRANCA_CONCLUIDA).query(Integer.class).single()).isEqualTo(1);
	}

	@Test
	void repetirAChaveDevolveAMesmaRespostaComOuSemRedis() throws Exception {
		var primeira = criar("repetida", corpo(7000));
		var doRedis = criar("repetida", corpo(7000));
		apagarCacheDeIdempotencia();
		var doBanco = criar("repetida", corpo(7000));

		assertThat(primeira.statusCode()).isEqualTo(201);
		for (var repetida : new HttpResponse<?>[] {doRedis, doBanco}) {
			assertThat(repetida.statusCode()).isEqualTo(200);
			assertThat(repetida.headers().firstValue("Idempotency-Replayed")).contains("true");
			assertThat(repetida.body()).isEqualTo(primeira.body());
		}
		assertThat(json(ler("/v1/cobrancas", chaveDaLoja)).size()).isEqualTo(1);
	}

	@Test
	void mesmaChaveComOutrosDadosERecusadaComOuSemRedis() throws Exception {
		criar("trocada", corpo(1000));

		assertThat(criar("trocada", corpo(2000)).statusCode()).isEqualTo(422);
		apagarCacheDeIdempotencia();
		assertThat(criar("trocada", corpo(2000)).statusCode()).isEqualTo(422);
	}

	@Test
	void pedidosSimultaneosComAMesmaChaveCriamUmaCobranca() throws Exception {
		var total = 12;
		var largada = new CountDownLatch(1);
		Callable<HttpResponse<String>> pedido = () -> {
			largada.await();
			return criar("simultanea", corpo(3000));
		};
		var respostas = new ArrayList<HttpResponse<String>>();
		try (var executor = Executors.newFixedThreadPool(total)) {
			var futuros = new ArrayList<java.util.concurrent.Future<HttpResponse<String>>>();
			for (int i = 0; i < total; i++) {
				futuros.add(executor.submit(pedido));
			}
			largada.countDown();
			for (var futuro : futuros) {
				respostas.add(futuro.get());
			}
		}

		assertThat(respostas).extracting(HttpResponse::statusCode).containsOnly(200, 201);
		assertThat(respostas).filteredOn(r -> r.statusCode() == 201).hasSize(1);
		assertThat(respostas).extracting(HttpResponse::body).containsOnly(respostas.getFirst().body());
		var id = json(respostas.getFirst()).get("id").asString();
		assertThat(jdbc.sql("SELECT count(*) FROM outbox WHERE chave = ?").param(id).query(Integer.class).single())
				.isEqualTo(1);
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"{\"valorCentavos\": 0, \"metodo\": \"PIX\", \"descricao\": \"x\"}",
			"{\"valorCentavos\": -5, \"metodo\": \"PIX\", \"descricao\": \"x\"}",
			"{\"valorCentavos\": 100, \"metodo\": \"BOLETO\", \"descricao\": \"x\"}",
			"{\"valorCentavos\": 100, \"metodo\": \"PIX\", \"descricao\": \" \"}",
			"{\"valorCentavos\": 100, \"descricao\": \"x\"}",
	})
	void recusaDadosInvalidos(String corpo) throws Exception {
		assertThat(criar("invalida", corpo).statusCode()).isEqualTo(400);
	}

	@Test
	void umaLojaNaoVeACobrancaDaOutra() throws Exception {
		var id = json(criar("privada", corpo(1000))).get("id").asString();
		var outra = novaLoja();

		assertThat(ler("/v1/cobrancas/" + id, outra).statusCode()).isEqualTo(404);
		assertThat(json(ler("/v1/cobrancas", outra)).size()).isZero();
	}

	@ParameterizedTest
	@ValueSource(strings = {"/v1/cobrancas", "/%761/cobrancas", "/v1;x=1/cobrancas", "/actuator/health;/../v1/cobrancas", "/v1/webhook", "/v1/webhook/entregas",
			"/rota-que-nao-existe"})
	void semChaveNadaPassa(String caminho) throws Exception {
		// 400: o Tomcat recusa o caminho antes de chegar à aplicação.
		assertThat(ler(caminho, null).statusCode()).isIn(400, 401);
		assertThat(ler(caminho, "chave-errada").statusCode()).isIn(400, 401);
	}

	@Test
	void respostasNaoVaoParaCacheNemTemOTipoAdivinhado() throws Exception {
		for (var chave : new String[] {chaveDaLoja, "chave-errada"}) {
			var cabecalhos = ler("/v1/cobrancas", chave).headers();
			assertThat(cabecalhos.firstValue("Cache-Control")).contains("no-store");
			assertThat(cabecalhos.firstValue("X-Content-Type-Options")).contains("nosniff");
		}
	}

	@Test
	void healthCheckEAbertoESemDetalhes() throws Exception {
		var resposta = ler("/actuator/health", null);

		assertThat(resposta.statusCode()).isEqualTo(200);
		assertThat(json(resposta).has("components")).isFalse();
	}

	private void apagarCacheDeIdempotencia() {
		var chaves = redis.keys("idempotencia:*");
		assertThat(chaves).isNotEmpty();
		redis.delete(chaves);
	}
}
