package dev.zkros.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

class ExtratoTest extends ApiTestBase {

	@Autowired
	JdbcClient jdbc;

	@Test
	void somaOSaldoDoMaisAntigoParaOMaisNovo() throws Exception {
		venda(1000, 10);
		venda(500, 0);
		var ultima = venda(2000, 20);

		var extrato = json(ler("/v1/extrato", chaveDaLoja));

		assertThat(extrato.get("saldoCentavos").asLong()).isEqualTo(3470);
		assertThat(extrato.get("lancamentos").valueStream().map(l -> l.get("saldoCentavos").asLong()))
				.containsExactly(3470L, 1490L, 990L);
		var primeiro = extrato.get("lancamentos").get(0);
		assertThat(primeiro.get("cobrancaId").asString()).isEqualTo(ultima);
		assertThat(primeiro.get("valorCentavos").asLong()).isEqualTo(2000);
		assertThat(primeiro.get("tarifaCentavos").asLong()).isEqualTo(20);
		assertThat(primeiro.get("liquidoCentavos").asLong()).isEqualTo(1980);

		// O limite corta a lista, não o saldo.
		var curto = json(ler("/v1/extrato?limite=1", chaveDaLoja));
		assertThat(curto.get("lancamentos").size()).isEqualTo(1);
		assertThat(curto.get("saldoCentavos").asLong()).isEqualTo(3470);
	}

	@Test
	void umaLojaNaoVeOExtratoDaOutra() throws Exception {
		venda(1000, 10);

		var outra = json(ler("/v1/extrato", novaLoja()));
		assertThat(outra.get("saldoCentavos").asLong()).isZero();
		assertThat(outra.get("lancamentos").size()).isZero();
		assertThat(ler("/v1/extrato", null).statusCode()).isEqualTo(401);
		assertThat(ler("/v1/extrato?limite=101", chaveDaLoja).statusCode()).isEqualTo(400);
	}

	private String venda(long valor, long tarifa) throws Exception {
		var cobranca = json(criar(UUID.randomUUID().toString(), corpo(valor))).get("id").asString();
		jdbc.sql("""
				WITH l AS (
				    INSERT INTO lancamentos (loja_id, cobranca_id, ocorrido_em)
				    SELECT loja_id, id, now() FROM cobrancas WHERE id = :cobranca RETURNING id
				)
				INSERT INTO partidas SELECT id, conta, tipo, valor FROM l, (VALUES ('A_RECEBER', 'DEBITO', :valor),
				    ('SALDO_LOJA', 'CREDITO', :liquido), ('RECEITA_TARIFA', 'CREDITO', :tarifa)) p (conta, tipo, valor)
				WHERE valor > 0
				""")
				.param("cobranca", UUID.fromString(cobranca)).param("valor", valor)
				.param("liquido", valor - tarifa).param("tarifa", tarifa).update();
		return cobranca;
	}
}
