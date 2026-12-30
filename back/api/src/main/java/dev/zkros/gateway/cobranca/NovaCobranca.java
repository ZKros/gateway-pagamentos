package dev.zkros.gateway.cobranca;

import dev.zkros.gateway.loja.Sha256;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record NovaCobranca(
		@Min(1) @Max(100_000_000) long valorCentavos,
		@NotNull MetodoPagamento metodo,
		@NotBlank @Size(max = 140) String descricao) {

	/** Identifica o conteúdo, para recusar a mesma chave de idempotência com dados diferentes. */
	String hash() {
		return Sha256.hex(valorCentavos + "|" + metodo + "|" + descricao);
	}
}
