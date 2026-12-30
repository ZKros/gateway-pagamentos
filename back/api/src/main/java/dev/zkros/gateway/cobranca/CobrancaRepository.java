package dev.zkros.gateway.cobranca;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class CobrancaRepository {

	private final JdbcClient jdbc;

	CobrancaRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/**
	 * Devolve falso se a chave de idempotência já existe. Com pedidos simultâneos, o segundo espera o
	 * primeiro terminar e então cai aqui.
	 */
	boolean inserir(UUID lojaId, String chave, String hash, Cobranca c) {
		return jdbc.sql("""
				INSERT INTO cobrancas (id, loja_id, chave_idempotencia, hash_requisicao, valor_centavos, metodo,
				                       descricao, status, criada_em, atualizada_em)
				VALUES (:id, :loja, :chave, :hash, :valor, :metodo, :descricao, :status, :criadaEm, :criadaEm)
				ON CONFLICT (loja_id, chave_idempotencia) DO NOTHING
				""")
				.param("id", c.id())
				.param("loja", lojaId)
				.param("chave", chave)
				.param("hash", hash)
				.param("valor", c.valorCentavos())
				.param("metodo", c.metodo().name())
				.param("descricao", c.descricao())
				.param("status", c.status().name())
				.param("criadaEm", utc(c.criadaEm()))
				.update() == 1;
	}

	RespostaGuardada respostaOriginal(UUID lojaId, String chave) {
		return jdbc.sql("SELECT * FROM cobrancas WHERE loja_id = :loja AND chave_idempotencia = :chave")
				.param("loja", lojaId)
				.param("chave", chave)
				.query((rs, n) -> new RespostaGuardada(rs.getString("hash_requisicao"), ler(rs).comoCriada()))
				.single();
	}

	Optional<Cobranca> buscar(UUID lojaId, UUID id) {
		return jdbc.sql("SELECT * FROM cobrancas WHERE id = :id AND loja_id = :loja")
				.param("id", id)
				.param("loja", lojaId)
				.query((rs, n) -> ler(rs))
				.optional();
	}

	List<Cobranca> listar(UUID lojaId, int limite) {
		return jdbc.sql("SELECT * FROM cobrancas WHERE loja_id = :loja ORDER BY criada_em DESC LIMIT :limite")
				.param("loja", lojaId)
				.param("limite", limite)
				.query((rs, n) -> ler(rs))
				.list();
	}

	record Concluida(UUID lojaId, Cobranca cobranca) {
	}

	/** Só sai de PENDENTE uma vez: um resultado repetido não altera nada e devolve vazio. */
	Optional<Concluida> concluir(UUID id, StatusCobranca status, String motivo, Instant quando) {
		return jdbc.sql("""
				UPDATE cobrancas SET status = :status, motivo = :motivo, atualizada_em = :quando
				WHERE id = :id AND status = 'PENDENTE'
				RETURNING *
				""")
				.param("status", status.name())
				.param("motivo", motivo)
				.param("quando", utc(quando))
				.param("id", id)
				.query((rs, n) -> new Concluida(rs.getObject("loja_id", UUID.class), ler(rs)))
				.optional();
	}

	boolean existe(UUID id) {
		return jdbc.sql("SELECT EXISTS (SELECT 1 FROM cobrancas WHERE id = :id)")
				.param("id", id)
				.query(Boolean.class)
				.single();
	}

	void registrarEvento(UUID cobrancaId, StatusCobranca status, Instant quando) {
		jdbc.sql("INSERT INTO cobranca_eventos (cobranca_id, status, ocorrido_em) VALUES (:id, :status, :quando)")
				.param("id", cobrancaId)
				.param("status", status.name())
				.param("quando", utc(quando))
				.update();
	}

	List<EventoDaCobranca> eventos(UUID cobrancaId) {
		return jdbc.sql("SELECT status, ocorrido_em FROM cobranca_eventos WHERE cobranca_id = :id ORDER BY id")
				.param("id", cobrancaId)
				.query((rs, n) -> new EventoDaCobranca(StatusCobranca.valueOf(rs.getString("status")),
						instante(rs, "ocorrido_em")))
				.list();
	}

	private static Cobranca ler(ResultSet rs) throws SQLException {
		return new Cobranca(rs.getObject("id", UUID.class), rs.getLong("valor_centavos"),
				MetodoPagamento.valueOf(rs.getString("metodo")), rs.getString("descricao"),
				StatusCobranca.valueOf(rs.getString("status")), rs.getString("motivo"),
				instante(rs, "criada_em"), instante(rs, "atualizada_em"));
	}

	private static OffsetDateTime utc(Instant instante) {
		return instante.atOffset(ZoneOffset.UTC);
	}

	private static Instant instante(ResultSet rs, String coluna) throws SQLException {
		return rs.getObject(coluna, OffsetDateTime.class).toInstant();
	}
}
