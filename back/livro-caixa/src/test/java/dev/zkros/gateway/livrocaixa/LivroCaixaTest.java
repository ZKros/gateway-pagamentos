package dev.zkros.gateway.livrocaixa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import dev.zkros.gateway.apoio.Embutidos;
import dev.zkros.gateway.comum.CobrancaConcluida;
import dev.zkros.gateway.comum.EventoJson;
import dev.zkros.gateway.comum.Topicos;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(properties = "spring.main.keep-alive=false")
class LivroCaixaTest {

	@DynamicPropertySource
	static void propriedades(DynamicPropertyRegistry registro) {
		registro.add("spring.datasource.url", Embutidos::postgres);
		registro.add("spring.datasource.username", () -> "postgres");
		registro.add("spring.datasource.password", () -> "postgres");
		registro.add("spring.kafka.bootstrap-servers", Embutidos::kafka);
	}

	@Autowired
	KafkaTemplate<String, String> kafka;

	@Autowired
	JdbcClient jdbc;

	private final UUID lojaId = UUID.randomUUID();

	@BeforeEach
	void criarLoja() {
		jdbc.sql("INSERT INTO lojas (id, nome, chave_hash) VALUES (?, 'Teste', ?)")
				.params(lojaId, lojaId.toString()).update();
	}

	@Test
	void lancaAVendaUmaVezSoMesmoComEventoRepetido() {
		var venda = evento(10_000, "CARTAO", "APROVADA");

		publicar(venda, venda);
		publicar(venda, venda);
		esperarMarco(venda);

		assertThat(partidas(venda)).containsExactly("A_RECEBER DEBITO 10000", "RECEITA_TARIFA CREDITO 399",
				"SALDO_LOJA CREDITO 9601");
	}

	@Test
	void vendaDePoucosCentavosNaoTemTarifa() {
		var venda = evento(1, "PIX", "APROVADA");

		publicar(venda, venda);
		esperarMarco(venda);

		assertThat(partidas(venda)).containsExactly("A_RECEBER DEBITO 1", "SALDO_LOJA CREDITO 1");
	}

	@Test
	void cobrancaRecusadaNaoMovimentaDinheiro() {
		var recusada = evento(5051, "PIX", "RECUSADA");

		publicar(recusada, recusada);
		esperarMarco(recusada);

		assertThat(partidas(recusada)).isEmpty();
	}

	@Test
	void oBancoRecusaLancamentoDesequilibrado() {
		var cobranca = evento(1000, "PIX", "APROVADA").cobrancaId();

		assertThatThrownBy(() -> jdbc.sql("INSERT INTO lancamentos (loja_id, cobranca_id, ocorrido_em) VALUES (?, ?, now())")
				.params(lojaId, cobranca).update())
				.isInstanceOf(DataAccessException.class).hasMessageContaining("desequilibrado");
		assertThatThrownBy(() -> jdbc.sql("""
				WITH l AS (INSERT INTO lancamentos (loja_id, cobranca_id, ocorrido_em) VALUES (?, ?, now()) RETURNING id)
				INSERT INTO partidas SELECT id, conta, tipo, valor FROM l,
				    (VALUES ('A_RECEBER', 'DEBITO', 1000), ('SALDO_LOJA', 'CREDITO', 999)) p (conta, tipo, valor)
				""").params(lojaId, cobranca).update())
				.isInstanceOf(DataAccessException.class).hasMessageContaining("desequilibrado");
		assertThat(jdbc.sql("SELECT count(*) FROM lancamentos WHERE cobranca_id = ?").param(cobranca)
				.query(Long.class).single()).isZero();
	}

	@Test
	void oBancoNaoDeixaAlterarNemApagar() {
		for (var comando : List.of("UPDATE partidas SET valor_centavos = 1", "DELETE FROM partidas",
				"UPDATE lancamentos SET ocorrido_em = now()", "DELETE FROM lancamentos",
				"TRUNCATE lancamentos, partidas")) {
			assertThatThrownBy(() -> jdbc.sql(comando).update())
					.as(comando).isInstanceOf(DataAccessException.class).hasMessageContaining("não aceita");
		}
	}

	private CobrancaConcluida evento(long valor, String metodo, String status) {
		var id = UUID.randomUUID();
		jdbc.sql("""
				INSERT INTO cobrancas (id, loja_id, chave_idempotencia, hash_requisicao, valor_centavos, metodo,
				                       descricao, status, criada_em, atualizada_em)
				VALUES (?, ?, ?, '', ?, ?, 'Pedido', ?, now(), now())
				""").params(id, lojaId, id.toString(), valor, metodo, status).update();
		return new CobrancaConcluida(id, lojaId, valor, metodo, "Pedido", status, null, Instant.now(), Instant.now());
	}

	/** A chave define a partição: com a mesma chave, os eventos são lidos na ordem. */
	private void publicar(CobrancaConcluida chave, CobrancaConcluida evento) {
		kafka.send(Topicos.COBRANCA_CONCLUIDA, chave.cobrancaId().toString(), EventoJson.escrever(evento)).join();
	}

	/** Uma venda posterior na mesma partição: quando ela aparece, tudo o que veio antes já foi lido. */
	private void esperarMarco(CobrancaConcluida chave) {
		var marco = evento(1000, "PIX", "APROVADA");
		publicar(chave, marco);
		await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertThat(partidas(marco)).hasSize(3));
	}

	private List<String> partidas(CobrancaConcluida c) {
		return jdbc.sql("""
				SELECT p.conta || ' ' || p.tipo || ' ' || p.valor_centavos
				FROM partidas p JOIN lancamentos l ON l.id = p.lancamento_id
				WHERE l.cobranca_id = ? ORDER BY p.conta
				""").param(c.cobrancaId()).query(String.class).list();
	}
}
