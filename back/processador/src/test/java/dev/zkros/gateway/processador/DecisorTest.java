package dev.zkros.gateway.processador;

import static org.assertj.core.api.Assertions.assertThat;

import dev.zkros.gateway.comum.CobrancaCriada;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DecisorTest {

	@ParameterizedTest
	@CsvSource({
			"1,         true,",
			"5000,      true,",
			"5051,      false, SALDO_INSUFICIENTE",
			"1000000,   true,",
			"1000001,   false, LIMITE_EXCEDIDO",
			"1000051,   false, LIMITE_EXCEDIDO",
	})
	void decidePeloValor(long valor, boolean aprovada, String motivo) {
		var cobranca = new CobrancaCriada(UUID.randomUUID(), UUID.randomUUID(), valor, "PIX", Instant.EPOCH);

		var resultado = Decisor.decidir(cobranca, Instant.EPOCH);

		assertThat(resultado.cobrancaId()).isEqualTo(cobranca.cobrancaId());
		assertThat(resultado.aprovada()).isEqualTo(aprovada);
		assertThat(resultado.motivo()).isEqualTo(motivo);
	}
}
