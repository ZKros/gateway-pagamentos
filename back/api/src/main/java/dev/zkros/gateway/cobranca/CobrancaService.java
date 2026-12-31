package dev.zkros.gateway.cobranca;

import dev.zkros.gateway.comum.CobrancaConcluida;
import dev.zkros.gateway.comum.CobrancaCriada;
import dev.zkros.gateway.comum.CobrancaResultado;
import dev.zkros.gateway.comum.Topicos;
import dev.zkros.gateway.outbox.Outbox;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class CobrancaService {

	public record Criacao(Cobranca cobranca, boolean repetida) {
	}

	private final CobrancaRepository cobrancas;
	private final CacheDeIdempotencia cache;
	private final Outbox outbox;
	private final TransactionTemplate transacao;
	private final MetricasDeCobranca metricas;

	CobrancaService(CobrancaRepository cobrancas, CacheDeIdempotencia cache, Outbox outbox,
			TransactionTemplate transacao, MetricasDeCobranca metricas) {
		this.cobrancas = cobrancas;
		this.cache = cache;
		this.outbox = outbox;
		this.transacao = transacao;
		this.metricas = metricas;
	}

	public Criacao criar(UUID lojaId, String chave, NovaCobranca nova) {
		var guardada = cache.buscar(lojaId, chave);
		if (guardada.isPresent()) {
			return repetir(guardada.get(), nova);
		}

		var cobranca = pendente(nova);
		var inserida = transacao.execute(status -> gravar(lojaId, chave, nova, cobranca));
		if (inserida) {
			metricas.criada(cobranca);
		}
		// O cache só é preenchido depois do commit: nunca aponta para uma cobrança desfeita.
		var resposta = inserida
				? new RespostaGuardada(nova.hash(), cobranca)
				: cobrancas.respostaOriginal(lojaId, chave);
		cache.guardar(lojaId, chave, resposta);
		return inserida ? new Criacao(cobranca, false) : repetir(resposta, nova);
	}

	/** Cobrança, histórico e evento entram juntos ou não entram. */
	private boolean gravar(UUID lojaId, String chave, NovaCobranca nova, Cobranca c) {
		if (!cobrancas.inserir(lojaId, chave, nova.hash(), c)) {
			return false;
		}
		cobrancas.registrarEvento(c.id(), c.status(), c.criadaEm());
		outbox.adicionar(Topicos.COBRANCA_CRIADA, c.id().toString(),
				new CobrancaCriada(c.id(), lojaId, c.valorCentavos(), c.metodo().name(), c.criadaEm()));
		return true;
	}

	private static Criacao repetir(RespostaGuardada resposta, NovaCobranca nova) {
		if (!resposta.hashRequisicao().equals(nova.hash())) {
			throw new ChaveReutilizadaException();
		}
		return new Criacao(resposta.cobranca(), true);
	}

	private static Cobranca pendente(NovaCobranca nova) {
		// O PostgreSQL guarda microssegundos; cortar aqui mantém as respostas idênticas.
		var agora = Instant.now().truncatedTo(ChronoUnit.MICROS);
		return new Cobranca(UUID.randomUUID(), nova.valorCentavos(), nova.metodo(), nova.descricao(),
				StatusCobranca.PENDENTE, null, agora, agora);
	}

	/** Devolve a cobrança só na vez em que ela muda de estado: vazio se o resultado é repetido. */
	@Transactional
	public Optional<Cobranca> registrarResultado(CobrancaResultado r) {
		var status = r.aprovada() ? StatusCobranca.APROVADA : StatusCobranca.RECUSADA;
		var concluida = cobrancas.concluir(r.cobrancaId(), status, r.motivo(), r.ocorridoEm());
		if (concluida.isPresent()) {
			var c = concluida.get().cobranca();
			cobrancas.registrarEvento(c.id(), status, r.ocorridoEm());
			outbox.adicionar(Topicos.COBRANCA_CONCLUIDA, c.id().toString(),
					new CobrancaConcluida(c.id(), concluida.get().lojaId(), c.valorCentavos(), c.metodo().name(),
							c.descricao(), status.name(), c.motivo(), c.criadaEm(), c.atualizadaEm()));
		} else if (!cobrancas.existe(r.cobrancaId())) {
			throw new IllegalStateException("Resultado de cobrança desconhecida: " + r.cobrancaId());
		}
		return concluida.map(CobrancaRepository.Concluida::cobranca);
	}

	public List<Cobranca> listar(UUID lojaId, int limite) {
		return cobrancas.listar(lojaId, limite);
	}

	public Cobranca buscar(UUID lojaId, UUID id) {
		return cobrancas.buscar(lojaId, id).orElseThrow(CobrancaNaoEncontradaException::new);
	}

	public List<EventoDaCobranca> eventos(UUID cobrancaId) {
		return cobrancas.eventos(cobrancaId);
	}
}
