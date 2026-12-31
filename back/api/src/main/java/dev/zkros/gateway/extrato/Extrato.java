package dev.zkros.gateway.extrato;

import dev.zkros.gateway.cobranca.MetodoPagamento;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Do mais novo para o mais antigo. O saldo de cada lançamento já inclui ele mesmo. */
public record Extrato(long saldoCentavos, List<Lancamento> lancamentos) {

	public record Lancamento(long id, UUID cobrancaId, String descricao, MetodoPagamento metodo, long valorCentavos,
			long tarifaCentavos, long liquidoCentavos, long saldoCentavos, Instant ocorridoEm) {
	}
}
