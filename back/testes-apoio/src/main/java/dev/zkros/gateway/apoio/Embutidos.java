package dev.zkros.gateway.apoio;

import com.github.fppt.jedismock.RedisServer;
import dev.zkros.gateway.comum.Topicos;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.EmbeddedKafkaKraftBroker;

/** Serviços embutidos, em portas livres. Cada um sobe uma vez por JVM, no primeiro uso. */
public final class Embutidos {

	private Embutidos() {
	}

	private static final class Kafka {
		static final EmbeddedKafkaBroker BROKER = new EmbeddedKafkaKraftBroker(1, 3,
				Topicos.COBRANCA_CRIADA, Topicos.COBRANCA_CRIADA + Topicos.SUFIXO_DLT,
				Topicos.COBRANCA_RESULTADO, Topicos.COBRANCA_RESULTADO + Topicos.SUFIXO_DLT,
				Topicos.COBRANCA_CONCLUIDA, Topicos.COBRANCA_CONCLUIDA + Topicos.SUFIXO_DLT);

		static {
			BROKER.afterPropertiesSet();
		}
	}

	private static final class Postgres {
		static final EmbeddedPostgres SERVIDOR = iniciar();

		private static EmbeddedPostgres iniciar() {
			try {
				return EmbeddedPostgres.start();
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		}
	}

	private static final class Redis {
		static final RedisServer SERVIDOR = iniciar();

		private static RedisServer iniciar() {
			try {
				return RedisServer.newRedisServer().start();
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		}
	}

	public static String kafka() {
		return Kafka.BROKER.getBrokersAsString();
	}

	public static String postgres() {
		return Postgres.SERVIDOR.getJdbcUrl("postgres", "postgres");
	}

	public static String redis() {
		return "redis://" + Redis.SERVIDOR.getHost() + ":" + Redis.SERVIDOR.getBindPort();
	}

	/** Lê o tópico desde o início e devolve as mensagens com a chave dada, até achar {@code quantas} ou dar 20 s. */
	public static List<String> mensagens(String topico, String chave, int quantas) {
		var achadas = new ArrayList<String>();
		var limite = System.nanoTime() + Duration.ofSeconds(20).toNanos();
		Map<String, Object> config = Map.of("bootstrap.servers", kafka(), "group.id", "teste-" + UUID.randomUUID(),
				"auto.offset.reset", "earliest");
		try (var consumidor = new KafkaConsumer<>(config, new StringDeserializer(), new StringDeserializer())) {
			consumidor.subscribe(List.of(topico));
			while (achadas.size() < quantas && System.nanoTime() < limite) {
				consumidor.poll(Duration.ofMillis(200)).forEach(registro -> {
					if (chave.equals(registro.key())) {
						achadas.add(registro.value());
					}
				});
			}
		}
		return achadas;
	}
}
