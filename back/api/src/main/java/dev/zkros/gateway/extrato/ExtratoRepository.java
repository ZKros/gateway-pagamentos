package dev.zkros.gateway.extrato;

import dev.zkros.gateway.cobranca.MetodoPagamento;
import dev.zkros.gateway.extrato.Extrato.Lancamento;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Só lê: quem escreve no livro é o serviço livro-caixa. */
@Repository
public class ExtratoRepository {

	private final JdbcClient jdbc;

	ExtratoRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** O saldo é sempre a soma das partidas; não há um número guardado à parte que possa divergir delas. */
	public Extrato buscar(UUID lojaId, int limite) {
		var lancamentos = jdbc.sql("""
				SELECT l.id, l.cobranca_id, c.descricao, c.metodo, l.ocorrido_em, p.valor, p.tarifa, p.liquido,
				       sum(p.liquido) OVER (ORDER BY l.id) AS saldo
				FROM lancamentos l
				JOIN cobrancas c ON c.id = l.cobranca_id
				CROSS JOIN LATERAL (
				    SELECT coalesce(sum(valor_centavos) FILTER (WHERE conta = 'A_RECEBER'), 0) AS valor,
				           coalesce(sum(valor_centavos) FILTER (WHERE conta = 'RECEITA_TARIFA'), 0) AS tarifa,
				           coalesce(sum(valor_centavos) FILTER (WHERE conta = 'SALDO_LOJA'), 0) AS liquido
				    FROM partidas WHERE lancamento_id = l.id
				) p
				WHERE l.loja_id = :loja
				ORDER BY l.id DESC LIMIT :limite
				""")
				.param("loja", lojaId)
				.param("limite", limite)
				.query((rs, n) -> new Lancamento(rs.getLong("id"), rs.getObject("cobranca_id", UUID.class),
						rs.getString("descricao"), MetodoPagamento.valueOf(rs.getString("metodo")), rs.getLong("valor"),
						rs.getLong("tarifa"), rs.getLong("liquido"), rs.getLong("saldo"),
						rs.getObject("ocorrido_em", OffsetDateTime.class).toInstant()))
				.list();
		return new Extrato(lancamentos.isEmpty() ? 0 : lancamentos.getFirst().saldoCentavos(), lancamentos);
	}
}
