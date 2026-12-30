package dev.zkros.gateway.loja;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LojaDemoTest {

	@ParameterizedTest
	@CsvSource({"curta", "troque-esta-chave-de-demonstracao"})
	void naoSobeComChaveFracaOuDeExemplo(String chave) {
		var demo = new LojaDemo(null, null, chave, "", "");

		assertThatThrownBy(() -> demo.run(null)).hasMessageContaining("LOJA_DEMO_CHAVE");
	}
}
