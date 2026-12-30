package dev.zkros.gateway.web;

import dev.zkros.gateway.cobranca.Cobranca;
import dev.zkros.gateway.cobranca.CobrancaService;
import dev.zkros.gateway.cobranca.EventoDaCobranca;
import dev.zkros.gateway.cobranca.NovaCobranca;
import dev.zkros.gateway.loja.Loja;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/cobrancas")
class CobrancaController {

	record Detalhe(Cobranca cobranca, List<EventoDaCobranca> eventos) {
	}

	private final CobrancaService servico;

	CobrancaController(CobrancaService servico) {
		this.servico = servico;
	}

	/** 201 quando cria; 200 quando a chave já foi usada e a resposta original é devolvida. */
	@PostMapping
	ResponseEntity<Cobranca> criar(@RequestAttribute(AutenticacaoFilter.LOJA) Loja loja,
			@RequestHeader("Idempotency-Key") @NotBlank @Size(max = 100) String chave,
			@RequestBody @Valid NovaCobranca nova) {
		var criacao = servico.criar(loja.id(), chave, nova);
		var cobranca = criacao.cobranca();
		return criacao.repetida()
				? ResponseEntity.ok().header("Idempotency-Replayed", "true").body(cobranca)
				: ResponseEntity.created(URI.create("/v1/cobrancas/" + cobranca.id())).body(cobranca);
	}

	@GetMapping
	List<Cobranca> listar(@RequestAttribute(AutenticacaoFilter.LOJA) Loja loja,
			@RequestParam(defaultValue = "50") @Min(1) @Max(100) int limite) {
		return servico.listar(loja.id(), limite);
	}

	@GetMapping("/{id}")
	Detalhe detalhar(@RequestAttribute(AutenticacaoFilter.LOJA) Loja loja, @PathVariable UUID id) {
		return new Detalhe(servico.buscar(loja.id(), id), servico.eventos(id));
	}
}
