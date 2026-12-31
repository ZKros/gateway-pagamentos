package dev.zkros.gateway.notificador;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Duration;
import java.util.stream.Stream;
import org.springframework.boot.convert.DurationStyle;
import org.springframework.stereotype.Component;

/** Quanto a loja espera, da criação da cobrança até confirmar o webhook, somando as novas tentativas. */
@Component
class MetricasDeEntrega {

	private static final Duration[] FAIXAS = Stream.of("500ms", "1s", "2s", "3s", "4s", "5s", "7s", "10s", "15s", "20s",
			"30s", "45s", "60s", "90s", "2m", "5m", "10m", "40m", "3h", "16h").map(DurationStyle::detectAndParse)
			.toArray(Duration[]::new);

	private final Timer tempo;

	MetricasDeEntrega(MeterRegistry registro) {
		this.tempo = Timer.builder("gateway.webhook.tempo")
				// Do caminho normal (segundos) à última nova tentativa (cerca de 15 h). O percentil é estimado dentro da
				// faixa: quanto mais estreita, menor o erro.
				.serviceLevelObjectives(FAIXAS)
				.register(registro);
	}

	void entregue(Duration desdeACriacao) {
		tempo.record(desdeACriacao);
	}
}
