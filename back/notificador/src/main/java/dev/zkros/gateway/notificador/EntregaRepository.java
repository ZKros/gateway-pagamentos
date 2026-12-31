package dev.zkros.gateway.notificador;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class EntregaRepository {

	record Envio(UUID id, String corpo, int tentativa, String url, String segredo) {
	}

	private final JdbcClient jdbc;

	EntregaRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** Não faz nada se a loja não tem webhook ou se o evento já virou entrega. */
	void criar(UUID id, UUID lojaId, UUID cobrancaId, String tipo, String corpo) {
		jdbc.sql("""
				INSERT INTO entregas (id, loja_id, cobranca_id, tipo, corpo)
				SELECT :id, loja_id, :cobranca, :tipo, :corpo FROM webhooks WHERE loja_id = :loja
				ON CONFLICT (cobranca_id, tipo) DO NOTHING
				""")
				.param("id", id)
				.param("loja", lojaId)
				.param("cobranca", cobrancaId)
				.param("tipo", tipo)
				.param("corpo", corpo)
				.update();
	}

	/**
	 * Pega entregas vencidas e as esconde das outras instâncias durante a {@code reserva}. Se este
	 * processo cair no meio do envio, a reserva vence e outro tenta de novo.
	 */
	List<Envio> reservar(int limite, Duration reserva) {
		return jdbc.sql("""
				WITH vencidas AS (
				    SELECT id FROM entregas
				    WHERE status = 'PENDENTE' AND proxima_tentativa <= now()
				    ORDER BY proxima_tentativa LIMIT :limite
				    FOR UPDATE SKIP LOCKED
				)
				UPDATE entregas e
				SET tentativas = e.tentativas + 1, proxima_tentativa = now() + make_interval(secs => :reserva)
				FROM vencidas v, webhooks w
				WHERE e.id = v.id AND w.loja_id = e.loja_id
				RETURNING e.id, e.corpo, e.tentativas, w.url, w.segredo
				""")
				.param("limite", limite)
				.param("reserva", reserva.toMillis() / 1000.0)
				.query((rs, n) -> new Envio(rs.getObject("id", UUID.class), rs.getString("corpo"),
						rs.getInt("tentativas"), rs.getString("url"), rs.getString("segredo")))
				.list();
	}

	/** Devolve o tempo desde a criação da cobrança, ou vazio se a entrega já estava confirmada. */
	Optional<Duration> entregue(Envio envio) {
		return jdbc.sql("""
				UPDATE entregas e SET status = 'ENTREGUE', entregue_em = now(), ultimo_erro = NULL
				FROM cobrancas c
				WHERE e.id = :id AND e.status <> 'ENTREGUE' AND c.id = e.cobranca_id
				RETURNING extract(epoch FROM e.entregue_em - c.criada_em) * 1000 AS espera_ms
				""")
				.param("id", envio.id())
				.query((rs, n) -> Duration.ofMillis(rs.getLong("espera_ms")))
				.optional();
	}

	/** As falhas só valem se ninguém tentou de novo nesse meio-tempo: daí a conferência de {@code tentativas}. */
	void tentarDepois(Envio envio, String erro, Duration espera) {
		jdbc.sql("""
				UPDATE entregas SET ultimo_erro = :erro, proxima_tentativa = now() + make_interval(secs => :espera)
				WHERE id = :id AND status = 'PENDENTE' AND tentativas = :tentativa
				""")
				.param("erro", erro)
				.param("espera", espera.toMillis() / 1000.0)
				.param("id", envio.id())
				.param("tentativa", envio.tentativa())
				.update();
	}

	void desistir(Envio envio, String erro) {
		jdbc.sql("""
				UPDATE entregas SET ultimo_erro = :erro, status = 'FALHOU'
				WHERE id = :id AND status = 'PENDENTE' AND tentativas = :tentativa
				""")
				.param("erro", erro)
				.param("id", envio.id())
				.param("tentativa", envio.tentativa())
				.update();
	}
}
