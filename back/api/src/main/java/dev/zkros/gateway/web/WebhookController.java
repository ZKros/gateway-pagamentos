package dev.zkros.gateway.web;

import dev.zkros.gateway.loja.Loja;
import dev.zkros.gateway.webhook.Entrega;
import dev.zkros.gateway.webhook.WebhookService;
import dev.zkros.gateway.webhook.WebhookService.Webhook;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/webhook")
class WebhookController {

	record Pedido(String url) {
	}

	private final WebhookService servico;

	WebhookController(WebhookService servico) {
		this.servico = servico;
	}

	@GetMapping
	Webhook buscar(@RequestAttribute(AutenticacaoFilter.LOJA) Loja loja) {
		return servico.buscar(loja.id());
	}

	@PutMapping
	Webhook salvar(@RequestAttribute(AutenticacaoFilter.LOJA) Loja loja, @RequestBody Pedido pedido) {
		return servico.salvar(loja.id(), pedido.url());
	}

	@DeleteMapping
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void remover(@RequestAttribute(AutenticacaoFilter.LOJA) Loja loja) {
		servico.remover(loja.id());
	}

	@GetMapping("/entregas")
	List<Entrega> entregas(@RequestAttribute(AutenticacaoFilter.LOJA) Loja loja,
			@RequestParam(defaultValue = "50") @Min(1) @Max(100) int limite) {
		return servico.entregas(loja.id(), limite);
	}

	@PostMapping("/entregas/{id}/reenviar")
	@ResponseStatus(HttpStatus.ACCEPTED)
	void reenviar(@RequestAttribute(AutenticacaoFilter.LOJA) Loja loja, @PathVariable UUID id) {
		servico.reenviar(loja.id(), id);
	}
}
