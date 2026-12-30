package dev.zkros.gateway.webhook;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class WebhookRepository {

	private final JdbcClient jdbc;

	WebhookRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	Optional<String> url(UUID lojaId) {
		return jdbc.sql("SELECT url FROM webhooks WHERE loja_id = :loja").param("loja", lojaId).query(String.class)
				.optional();
	}

	public boolean criarSeNaoExistir(UUID lojaId, String url, String segredo) {
		return jdbc.sql("""
				INSERT INTO webhooks (loja_id, url, segredo) VALUES (:loja, :url, :segredo)
				ON CONFLICT (loja_id) DO NOTHING
				""")
				.param("loja", lojaId)
				.param("url", url)
				.param("segredo", segredo)
				.update() == 1;
	}

	void trocarUrl(UUID lojaId, String url) {
		jdbc.sql("UPDATE webhooks SET url = :url, atualizado_em = now() WHERE loja_id = :loja")
				.param("url", url)
				.param("loja", lojaId)
				.update();
	}

	void remover(UUID lojaId) {
		jdbc.sql("DELETE FROM webhooks WHERE loja_id = :loja").param("loja", lojaId).update();
		jdbc.sql("""
				UPDATE entregas SET status = 'FALHOU', ultimo_erro = 'Webhook removido'
				WHERE loja_id = :loja AND status = 'PENDENTE'
				""").param("loja", lojaId).update();
	}

	List<Entrega> entregas(UUID lojaId, int limite) {
		return jdbc.sql("SELECT * FROM entregas WHERE loja_id = :loja ORDER BY criada_em DESC LIMIT :limite")
				.param("loja", lojaId)
				.param("limite", limite)
				.query((rs, n) -> ler(rs))
				.list();
	}

	/** Volta a entrega para a fila, para agora. Se já tinha esgotado as tentativas, ganha mais uma. */
	boolean reenviar(UUID lojaId, UUID id) {
		return jdbc.sql("""
				UPDATE entregas SET status = 'PENDENTE', proxima_tentativa = now()
				WHERE id = :id AND loja_id = :loja AND status <> 'ENTREGUE'
				  AND EXISTS (SELECT 1 FROM webhooks WHERE loja_id = :loja)
				""")
				.param("id", id)
				.param("loja", lojaId)
				.update() == 1;
	}

	private static Entrega ler(ResultSet rs) throws SQLException {
		var status = rs.getString("status");
		return new Entrega(rs.getObject("id", UUID.class), rs.getObject("cobranca_id", UUID.class),
				rs.getString("tipo"), status, rs.getInt("tentativas"),
				status.equals("PENDENTE") ? instante(rs, "proxima_tentativa") : null, rs.getString("ultimo_erro"),
				instante(rs, "criada_em"), instante(rs, "entregue_em"));
	}

	private static Instant instante(ResultSet rs, String coluna) throws SQLException {
		var valor = rs.getObject(coluna, OffsetDateTime.class);
		return valor == null ? null : valor.toInstant();
	}
}
