package dev.zkros.gateway.notificador;

import dev.zkros.gateway.notificador.EntregaRepository.Envio;
import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Busca as entregas vencidas e envia várias ao mesmo tempo, para uma loja lenta não segurar as outras. */
@Component
class Entregador {

	static final int SIMULTANEOS = 50;

	private static final Logger log = LoggerFactory.getLogger(Entregador.class);

	private final EntregaRepository entregas;
	private final Carteiro carteiro;
	private final MetricasDeEntrega metricas;
	private final List<Duration> esperas;
	private final Duration reserva;
	private final Semaphore vagas = new Semaphore(SIMULTANEOS);
	private final ExecutorService envios = Executors.newVirtualThreadPerTaskExecutor();

	Entregador(EntregaRepository entregas, Carteiro carteiro, MetricasDeEntrega metricas,
			NotificadorProperties config) {
		this.entregas = entregas;
		this.carteiro = carteiro;
		this.metricas = metricas;
		this.esperas = config.esperas();
		// Bem maior que o prazo do envio: a reserva só vence se o processo caiu.
		this.reserva = config.prazo().multipliedBy(3).plusSeconds(10);
	}

	@Scheduled(fixedDelayString = "${notificador.intervalo-ms}")
	void enviarVencidas() {
		int livres = vagas.drainPermits();
		int usadas = 0;
		try {
			if (livres > 0) {
				for (var envio : entregas.reservar(livres, reserva)) {
					envios.execute(() -> enviar(envio));
					usadas++;
				}
			}
		} catch (RuntimeException e) {
			log.warn("Não foi possível buscar entregas, tentando de novo em seguida: {}", e.getMessage());
		} finally {
			vagas.release(livres - usadas);
		}
	}

	private void enviar(Envio envio) {
		try {
			var erro = carteiro.enviar(envio);
			if (erro == null) {
				entregas.entregue(envio).ifPresent(metricas::entregue);
			} else if (envio.tentativa() <= esperas.size()) {
				entregas.tentarDepois(envio, erro, esperas.get(envio.tentativa() - 1));
			} else {
				entregas.desistir(envio, erro);
				log.warn("Entrega {} falhou em definitivo depois de {} tentativas: {}", envio.id(), envio.tentativa(), erro);
			}
		} catch (RuntimeException e) {
			// A reserva vence sozinha e a entrega é tentada de novo.
			log.error("Erro inesperado na entrega {}", envio.id(), e);
		} finally {
			vagas.release();
		}
	}

	/** Espera os envios em andamento terminarem. */
	@PreDestroy
	void fechar() {
		envios.close();
	}
}
