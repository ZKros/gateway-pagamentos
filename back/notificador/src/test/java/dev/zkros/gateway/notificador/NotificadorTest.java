package dev.zkros.gateway.notificador;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import dev.zkros.gateway.apoio.Embutidos;
import dev.zkros.gateway.comum.CobrancaConcluida;
import dev.zkros.gateway.comum.EventoJson;
import dev.zkros.gateway.comum.Topicos;
import io.micrometer.core.instrument.MeterRegistry;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(properties = {"notificador.intervalo-ms=50", "notificador.prazo=1s", "notificador.esperas=50ms,100ms",
		"notificador.hosts-internos=localhost"})
class NotificadorTest {

	private static final String SEGREDO = "segredo-de-teste";

	@DynamicPropertySource
	static void propriedades(DynamicPropertyRegistry registro) {
		registro.add("spring.datasource.url", Embutidos::postgres);
		registro.add("spring.datasource.username", () -> "postgres");
		registro.add("spring.datasource.password", () -> "postgres");
		registro.add("spring.kafka.bootstrap-servers", Embutidos::kafka);
	}

	record Recebido(String corpo, String assinatura, String eventoId) {
	}

	interface Loja {
		void responder(HttpExchange troca, int numero) throws Exception;
	}

	@Autowired
	KafkaTemplate<String, String> kafka;

	@Autowired
	JdbcClient jdbc;

	@Autowired
	MeterRegistry metricas;

	private final List<Recebido> recebidos = new CopyOnWriteArrayList<>();
	private final UUID lojaId = UUID.randomUUID();
	private HttpServer servidor;

	@BeforeEach
	void subirServidor() throws IOException {
		servidor = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		servidor.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
		servidor.start();
	}

	@AfterEach
	void pararServidor() {
		servidor.stop(0);
	}

	@Test
	void entregaUmaVezSoEAssinado() {
		lojaResponde("localhost", (troca, n) -> troca.sendResponseHeaders(204, -1));
		var evento = evento("APROVADA");

		publicar(evento);
		publicar(evento);
		publicar(evento);
		// Um evento posterior na mesma partição garante que os três foram lidos.
		var marco = evento("RECUSADA");
		kafka.send(Topicos.COBRANCA_CONCLUIDA, evento.cobrancaId().toString(), EventoJson.escrever(marco)).join();

		esperarStatus(marco, "ENTREGUE");
		esperarStatus(evento, "ENTREGUE");
		var meus = recebidos.stream().filter(r -> r.corpo().contains(evento.cobrancaId().toString())).toList();
		assertThat(meus).hasSize(1);

		var recebido = meus.getFirst();
		var corpo = EventoJson.ler(recebido.corpo(), Map.class);
		assertThat(corpo).containsEntry("tipo", "cobranca.aprovada").containsEntry("id", recebido.eventoId());
		assertThat(recebido.corpo()).contains("\"valorCentavos\":5000", "Café & pão");
		var horario = Long.parseLong(recebido.assinatura().replaceAll("t=(\\d+),.*", "$1"));
		assertThat(Instant.ofEpochSecond(horario)).isBetween(Instant.now().minusSeconds(60), Instant.now());
		assertThat(recebido.assinatura())
				.isEqualTo(Assinatura.gerar(SEGREDO, recebido.corpo(), Instant.ofEpochSecond(horario)));
	}

	@Test
	void repeteAteALojaConfirmarComOMesmoId() {
		lojaResponde("localhost", (troca, n) -> troca.sendResponseHeaders(n < 3 ? 500 : 200, -1));
		var evento = evento("APROVADA");

		publicar(evento);

		esperarStatus(evento, "ENTREGUE");
		assertThat(recebidos).hasSize(3);
		assertThat(recebidos).extracting(Recebido::eventoId).containsOnly(recebidos.getFirst().eventoId());
	}

	@Test
	void medeOTempoSoQuandoALojaConfirma() {
		lojaResponde("localhost", (troca, n) -> troca.sendResponseHeaders(n < 3 ? 500 : 200, -1));
		var tempo = metricas.get("gateway.webhook.tempo").timer();
		var antes = tempo.count();
		var totalAntes = tempo.totalTime(TimeUnit.SECONDS);
		var evento = evento("APROVADA");
		jdbc.sql("UPDATE cobrancas SET criada_em = now() - interval '1 minute' WHERE id = ?")
				.param(evento.cobrancaId()).update();

		publicar(evento);

		await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertThat(tempo.count()).isEqualTo(antes + 1));
		assertThat(tempo.totalTime(TimeUnit.SECONDS) - totalAntes).isBetween(60.0, 80.0);
	}

	@Test
	void desisteDepoisDaUltimaEspera() {
		lojaResponde("localhost", (troca, n) -> troca.sendResponseHeaders(503, -1));
		var evento = evento("APROVADA");

		publicar(evento);

		esperarStatus(evento, "FALHOU");
		assertThat(recebidos).hasSize(3);
		assertThat(erro(evento)).isEqualTo("A loja respondeu HTTP 503");
	}

	@Test
	void naoSegueRedirecionamento() {
		servidor.createContext("/outro", troca -> {
			recebidos.add(new Recebido("redirecionado", "", ""));
			troca.sendResponseHeaders(200, -1);
		});
		lojaResponde("localhost", (troca, n) -> {
			troca.getResponseHeaders().add("Location", "/outro");
			troca.sendResponseHeaders(307, -1);
		});
		var evento = evento("APROVADA");

		publicar(evento);

		esperarStatus(evento, "FALHOU");
		assertThat(recebidos).extracting(Recebido::corpo).doesNotContain("redirecionado");
	}

	@Test
	void cortaALojaQueRespondeAosPoucos() {
		lojaResponde("localhost", (troca, n) -> {
			troca.sendResponseHeaders(200, 0);
			for (int i = 0; i < 100; i++) {
				troca.getResponseBody().write('.');
				troca.getResponseBody().flush();
				Thread.sleep(200);
			}
		});
		var evento = evento("APROVADA");

		publicar(evento);

		esperarStatus(evento, "FALHOU");
		assertThat(erro(evento)).isEqualTo("A loja não respondeu a tempo");
	}

	@Test
	void naoConectaNaRedeInterna() {
		// O mesmo servidor, mas pelo IP: só o nome "localhost" está liberado.
		lojaResponde("127.0.0.1", (troca, n) -> troca.sendResponseHeaders(200, -1));
		var evento = evento("APROVADA");

		publicar(evento);

		esperarStatus(evento, "FALHOU");
		assertThat(erro(evento)).isEqualTo("Endereço não permitido");
		assertThat(recebidos).isEmpty();
	}

	private void lojaResponde(String host, Loja loja) {
		servidor.createContext("/webhook", troca -> {
			try (troca) {
				var corpo = new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
				var cabecalhos = troca.getRequestHeaders();
				recebidos.add(new Recebido(corpo, cabecalhos.getFirst(Assinatura.CABECALHO),
						cabecalhos.getFirst("Gateway-Evento-Id")));
				loja.responder(troca, recebidos.size());
			} catch (IOException e) {
				throw e;
			} catch (Exception e) {
				throw new IOException(e);
			}
		});
		jdbc.sql("INSERT INTO lojas (id, nome, chave_hash) VALUES (?, 'Teste', ?)")
				.params(lojaId, lojaId.toString()).update();
		jdbc.sql("INSERT INTO webhooks (loja_id, url, segredo) VALUES (?, ?, ?)")
				.params(lojaId, "http://" + host + ":" + servidor.getAddress().getPort() + "/webhook", SEGREDO).update();
	}

	private CobrancaConcluida evento(String status) {
		var id = UUID.randomUUID();
		jdbc.sql("""
				INSERT INTO cobrancas (id, loja_id, chave_idempotencia, hash_requisicao, valor_centavos, metodo,
				                       descricao, status, criada_em, atualizada_em)
				VALUES (?, ?, ?, '', 5000, 'PIX', 'Café & pão', ?, now(), now())
				""").params(id, lojaId, id.toString(), status).update();
		return new CobrancaConcluida(id, lojaId, 5000, "PIX", "Café & pão", status, null, Instant.now(), Instant.now());
	}

	private void publicar(CobrancaConcluida evento) {
		kafka.send(Topicos.COBRANCA_CONCLUIDA, evento.cobrancaId().toString(), EventoJson.escrever(evento)).join();
	}

	private void esperarStatus(CobrancaConcluida evento, String status) {
		await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertThat(coluna(evento, "status")).isEqualTo(status));
	}

	private String erro(CobrancaConcluida evento) {
		return coluna(evento, "ultimo_erro");
	}

	private String coluna(CobrancaConcluida evento, String coluna) {
		return jdbc.sql("SELECT " + coluna + " FROM entregas WHERE cobranca_id = ?").param(evento.cobrancaId())
				.query(String.class).optional().orElse(null);
	}
}
