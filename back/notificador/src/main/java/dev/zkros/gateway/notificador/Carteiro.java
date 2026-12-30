package dev.zkros.gateway.notificador;

import dev.zkros.gateway.notificador.EntregaRepository.Envio;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.net.UnknownHostException;
import java.time.Instant;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.apache.hc.core5.util.Timeout;
import org.springframework.stereotype.Component;

/** Faz um envio e diz o que deu errado, ou nulo se a loja confirmou com um 2xx. */
@Component
class Carteiro {

	private final CloseableHttpClient http;
	private final ScheduledExecutorService relogio = Executors.newSingleThreadScheduledExecutor(
			Thread.ofPlatform().name("prazo-dos-envios").daemon().factory());
	private final long prazoMs;

	Carteiro(NotificadorProperties config) {
		this.prazoMs = config.prazo().toMillis();
		var tempo = Timeout.ofMilliseconds(prazoMs);
		var conexoes = PoolingHttpClientConnectionManagerBuilder.create()
				.setDnsResolver(new DnsSemRedeInterna(config.hostsInternos()))
				.setDefaultConnectionConfig(ConnectionConfig.custom().setConnectTimeout(tempo).setSocketTimeout(tempo).build())
				.setMaxConnTotal(Entregador.SIMULTANEOS)
				.setMaxConnPerRoute(Entregador.SIMULTANEOS)
				.build();
		this.http = HttpClients.custom()
				.setConnectionManager(conexoes)
				.setUserAgent("gateway-pagamentos-webhook/1")
				// Quem repete é o agendador, e um redirecionamento conta como falha.
				.disableAutomaticRetries()
				.disableRedirectHandling()
				.disableCookieManagement()
				.build();
	}

	String enviar(Envio envio) {
		var pedido = new HttpPost(envio.url());
		pedido.setHeader(Assinatura.CABECALHO, Assinatura.gerar(envio.segredo(), envio.corpo(), Instant.now()));
		pedido.setHeader("Gateway-Evento-Id", envio.id().toString());
		pedido.setEntity(new StringEntity(envio.corpo(), ContentType.APPLICATION_JSON));

		// Os tempos do cliente valem por leitura; este limita o envio inteiro, mesmo com a loja mandando aos poucos.
		var prazo = relogio.schedule(pedido::cancel, prazoMs, TimeUnit.MILLISECONDS);
		try {
			int codigo = http.execute(pedido, resposta -> resposta.getCode());
			return codigo >= 200 && codigo < 300 ? null : "A loja respondeu HTTP " + codigo;
		} catch (DnsSemRedeInterna.BloqueadoException e) {
			return "Endereço não permitido";
		} catch (UnknownHostException e) {
			return "Endereço não encontrado";
		} catch (IOException e) {
			return pedido.isCancelled() || e instanceof java.net.SocketTimeoutException
					? "A loja não respondeu a tempo"
					: "Falha na conexão";
		} finally {
			prazo.cancel(false);
		}
	}

	@PreDestroy
	void fechar() throws IOException {
		relogio.shutdownNow();
		http.close();
	}
}
