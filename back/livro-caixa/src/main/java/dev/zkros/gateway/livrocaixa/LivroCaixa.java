package dev.zkros.gateway.livrocaixa;

import dev.zkros.gateway.comum.CobrancaConcluida;
import java.time.ZoneOffset;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
class LivroCaixa {

	private final JdbcClient jdbc;

	LivroCaixa(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** Débito do valor cheio em A_RECEBER; crédito do líquido para a loja e da tarifa para o gateway. */
	@Transactional
	public void registrarVenda(CobrancaConcluida venda, long tarifa) {
		var lancamento = jdbc.sql("""
				INSERT INTO lancamentos (loja_id, cobranca_id, ocorrido_em) VALUES (:loja, :cobranca, :quando)
				ON CONFLICT (cobranca_id) DO NOTHING
				RETURNING id
				""")
				.param("loja", venda.lojaId())
				.param("cobranca", venda.cobrancaId())
				.param("quando", venda.concluidaEm().atOffset(ZoneOffset.UTC))
				.query(Long.class)
				.optional();
		if (lancamento.isEmpty()) {
			return; // evento repetido
		}
		partida(lancamento.get(), "A_RECEBER", "DEBITO", venda.valorCentavos());
		partida(lancamento.get(), "SALDO_LOJA", "CREDITO", venda.valorCentavos() - tarifa);
		partida(lancamento.get(), "RECEITA_TARIFA", "CREDITO", tarifa);
	}

	private void partida(long lancamento, String conta, String tipo, long valor) {
		if (valor == 0) {
			return; // em vendas de poucos centavos, a tarifa arredonda para zero
		}
		jdbc.sql("INSERT INTO partidas (lancamento_id, conta, tipo, valor_centavos) VALUES (?, ?, ?, ?)")
				.params(lancamento, conta, tipo, valor)
				.update();
	}
}
