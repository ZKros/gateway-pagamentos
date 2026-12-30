package dev.zkros.gateway.comum;

import org.apache.kafka.common.TopicPartition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.ExponentialBackOff;
import tools.jackson.core.JacksonException;

/**
 * Falha passageira é repetida com espera crescente. Se continuar falhando, a mensagem vai para o tópico
 * "-dlt" e a fila anda. Mensagem ilegível vai direto: repetir não a conserta.
 */
@Configuration(proxyBeanMethods = false)
public class ErrosDoKafkaConfig {

	@Bean
	DefaultErrorHandler tratadorDeErrosDoKafka(KafkaTemplate<String, String> kafka) {
		var dlt = new DeadLetterPublishingRecoverer(kafka,
				(registro, erro) -> new TopicPartition(registro.topic() + Topicos.SUFIXO_DLT, registro.partition()));
		var espera = new ExponentialBackOff(500, 2);
		espera.setMaxElapsedTime(15_000);
		var tratador = new DefaultErrorHandler(dlt, espera);
		tratador.addNotRetryableExceptions(JacksonException.class);
		return tratador;
	}
}
