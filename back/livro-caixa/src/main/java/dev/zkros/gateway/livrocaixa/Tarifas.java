package dev.zkros.gateway.livrocaixa;

import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Quanto o gateway cobra por venda, em pontos-base (100 = 1%), para cada método de pagamento. */
@ConfigurationProperties("livro-caixa")
record Tarifas(Map<String, Integer> tarifas) {

	/** Arredonda para o centavo mais próximo; meio centavo sobe. */
	long calcular(String metodo, long valorCentavos) {
		var pontos = tarifas.get(metodo);
		if (pontos == null) {
			throw new IllegalArgumentException("Método sem tarifa configurada: " + metodo);
		}
		return Math.addExact(Math.multiplyExact(valorCentavos, pontos), 5_000) / 10_000;
	}
}
