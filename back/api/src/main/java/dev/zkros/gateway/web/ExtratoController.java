package dev.zkros.gateway.web;

import dev.zkros.gateway.extrato.Extrato;
import dev.zkros.gateway.extrato.ExtratoRepository;
import dev.zkros.gateway.loja.Loja;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ExtratoController {

	private final ExtratoRepository extratos;

	ExtratoController(ExtratoRepository extratos) {
		this.extratos = extratos;
	}

	@GetMapping("/v1/extrato")
	Extrato buscar(@RequestAttribute(AutenticacaoFilter.LOJA) Loja loja,
			@RequestParam(defaultValue = "50") @Min(1) @Max(100) int limite) {
		return extratos.buscar(loja.id(), limite);
	}
}
