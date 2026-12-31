package dev.zkros.gateway.livrocaixa;

import dev.zkros.gateway.comum.ErrosDoKafkaConfig;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@EnableConfigurationProperties(Tarifas.class)
@Import(ErrosDoKafkaConfig.class)
public class LivroCaixaApplication {

	public static void main(String[] args) {
		SpringApplication.run(LivroCaixaApplication.class, args);
	}
}
