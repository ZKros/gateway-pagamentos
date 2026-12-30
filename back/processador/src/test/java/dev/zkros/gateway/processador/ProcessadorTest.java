package dev.zkros.gateway.processador;

import static org.assertj.core.api.Assertions.assertThat;

import dev.zkros.gateway.apoio.Embutidos;
import dev.zkros.gateway.comum.CobrancaCriada;
import dev.zkros.gateway.comum.CobrancaResultado;
import dev.zkros.gateway.comum.EventoJson;
import dev.zkros.gateway.comum.Topicos;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(properties = {"processador.atraso-ms=0", "spring.main.keep-alive=false"})
class ProcessadorTest {

	@DynamicPropertySource
	static void propriedades(DynamicPropertyRegistry registro) {
		registro.add("spring.kafka.bootstrap-servers", Embutidos::kafka);
	}

	@Autowired
	KafkaTemplate<String, String> kafka;

	@Test
	void publicaOResultadoComAMesmaChave() {
		var id = UUID.randomUUID();
		var evento = new CobrancaCriada(id, UUID.randomUUID(), 5051, "CARTAO", Instant.now());

		kafka.send(Topicos.COBRANCA_CRIADA, id.toString(), EventoJson.escrever(evento)).join();

		var recebidas = Embutidos.mensagens(Topicos.COBRANCA_RESULTADO, id.toString(), 1);
		assertThat(recebidas).singleElement().satisfies(json -> {
			var resultado = EventoJson.ler(json, CobrancaResultado.class);
			assertThat(resultado.cobrancaId()).isEqualTo(id);
			assertThat(resultado.aprovada()).isFalse();
			assertThat(resultado.motivo()).isEqualTo("SALDO_INSUFICIENTE");
		});
	}

	@Test
	void mensagemIlegivelVaiParaADltSemTravarAFila() {
		var ruim = UUID.randomUUID().toString();
		kafka.send(Topicos.COBRANCA_CRIADA, 0, ruim, "isto não é json").join();
		var boa = UUID.randomUUID();
		var evento = new CobrancaCriada(boa, UUID.randomUUID(), 1000, "PIX", Instant.now());
		kafka.send(Topicos.COBRANCA_CRIADA, 0, boa.toString(), EventoJson.escrever(evento)).join();

		assertThat(Embutidos.mensagens(Topicos.COBRANCA_CRIADA + Topicos.SUFIXO_DLT, ruim, 1))
				.containsExactly("isto não é json");
		assertThat(Embutidos.mensagens(Topicos.COBRANCA_RESULTADO, boa.toString(), 1)).hasSize(1);
	}
}
