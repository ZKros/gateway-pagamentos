package dev.zkros.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "gateway.limite-por-minuto=3")
class LimiteDeRequisicoesTest extends ApiTestBase {

	@Test
	void bloqueiaALojaQueExagerouENaoAsOutras() throws Exception {
		// Sete pedidos com limite 3: mesmo que o minuto vire no meio, algum é bloqueado.
		var bloqueados = 0;
		for (int i = 0; i < 7; i++) {
			var resposta = ler("/v1/cobrancas", chaveDaLoja);
			if (resposta.statusCode() == 429) {
				bloqueados++;
				assertThat(resposta.headers().firstValue("Retry-After")).isPresent();
			}
		}

		assertThat(bloqueados).isPositive();
		assertThat(ler("/v1/cobrancas", novaLoja()).statusCode()).isEqualTo(200);
	}
}
