package dev.zkros.gateway.processador;

import dev.zkros.gateway.comum.ErrosDoKafkaConfig;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import(ErrosDoKafkaConfig.class)
public class ProcessadorApplication {

	public static void main(String[] args) {
		SpringApplication.run(ProcessadorApplication.class, args);
	}
}
