package dev.zkros.gateway.outbox;

import dev.zkros.gateway.comum.EventoJson;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Eventos esperando para ir ao Kafka. Gravar o evento na transação da cobrança evita que ele se perca
 * se a API cair entre salvar no banco e publicar.
 */
@Repository
public class Outbox {

	record Mensagem(long id, String topico, String chave, String conteudo) {
	}

	/** Identifica a trava do publicador no PostgreSQL. O número é arbitrário. */
	private static final long TRAVA = 7_301_001;

	private final JdbcClient jdbc;

	Outbox(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** Exige uma transação aberta: fora dela, o outbox não garantiria nada. */
	@Transactional(propagation = Propagation.MANDATORY)
	public void adicionar(String topico, String chave, Object evento) {
		jdbc.sql("INSERT INTO outbox (topico, chave, conteudo) VALUES (:topico, :chave, :conteudo)")
				.param("topico", topico)
				.param("chave", chave)
				.param("conteudo", EventoJson.escrever(evento))
				.update();
	}

	/** Só uma instância publica por vez, para manter a ordem. A trava é solta no fim da transação. */
	boolean assumirPublicacao() {
		return jdbc.sql("SELECT pg_try_advisory_xact_lock(:trava)").param("trava", TRAVA).query(Boolean.class).single();
	}

	List<Mensagem> pendentes(int limite) {
		return jdbc.sql("""
				SELECT id, topico, chave, conteudo FROM outbox
				WHERE publicado_em IS NULL ORDER BY id LIMIT :limite
				""")
				.param("limite", limite)
				.query((rs, n) -> new Mensagem(rs.getLong("id"), rs.getString("topico"), rs.getString("chave"),
						rs.getString("conteudo")))
				.list();
	}

	void marcarPublicadas(List<Long> ids) {
		jdbc.sql("UPDATE outbox SET publicado_em = now() WHERE id IN (:ids)").param("ids", ids).update();
	}
}
