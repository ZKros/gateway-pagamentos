package dev.zkros.gateway.loja;

import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class LojaRepository {

	private final JdbcClient jdbc;

	LojaRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public Optional<Loja> porChave(String chave) {
		return jdbc.sql("SELECT id, nome FROM lojas WHERE chave_hash = :hash")
				.param("hash", Sha256.hex(chave))
				.query((rs, n) -> new Loja(rs.getObject("id", UUID.class), rs.getString("nome")))
				.optional();
	}

	/** Não faz nada se a chave já existir. */
	public void criar(String nome, String chave) {
		jdbc.sql("INSERT INTO lojas (id, nome, chave_hash) VALUES (:id, :nome, :hash) ON CONFLICT (chave_hash) DO NOTHING")
				.param("id", UUID.randomUUID())
				.param("nome", nome)
				.param("hash", Sha256.hex(chave))
				.update();
	}
}
