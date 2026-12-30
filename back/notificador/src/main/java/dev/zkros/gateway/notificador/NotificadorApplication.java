package dev.zkros.gateway.notificador;

import dev.zkros.gateway.comum.ErrosDoKafkaConfig;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties(NotificadorProperties.class)
@Import(ErrosDoKafkaConfig.class)
public class NotificadorApplication {

	public static void main(String[] args) {
		SpringApplication.run(NotificadorApplication.class, args);
	}
}
