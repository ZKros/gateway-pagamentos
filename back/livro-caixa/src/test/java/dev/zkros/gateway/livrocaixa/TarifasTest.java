package dev.zkros.gateway.livrocaixa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TarifasTest {

	private final Tarifas tarifas = new Tarifas(Map.of("PIX", 99, "CARTAO", 399));

	@ParameterizedTest
	@CsvSource({"PIX,10000,99", "PIX,5000,50", "PIX,4999,49", "PIX,50,0", "PIX,51,1", "PIX,1,0", "CARTAO,10000,399",
			"CARTAO,1000000,39900"})
	void arredondaParaOCentavoMaisProximo(String metodo, long valor, long tarifa) {
		assertThat(tarifas.calcular(metodo, valor)).isEqualTo(tarifa);
	}

	@Test
	void recusaMetodoSemTarifa() {
		assertThatThrownBy(() -> tarifas.calcular("BOLETO", 1000)).hasMessageContaining("BOLETO");
	}
}
