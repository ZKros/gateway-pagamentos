package dev.zkros.gateway.web;

import dev.zkros.gateway.cobranca.ChaveReutilizadaException;
import dev.zkros.gateway.cobranca.CobrancaNaoEncontradaException;
import dev.zkros.gateway.comum.UrlDeWebhook;
import dev.zkros.gateway.webhook.WebhookNaoEncontradoException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
class ErrosHttp {

	@ExceptionHandler
	ProblemDetail naoEncontrada(CobrancaNaoEncontradaException e) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "Cobrança não encontrada.");
	}

	@ExceptionHandler
	ProblemDetail webhookNaoEncontrado(WebhookNaoEncontradoException e) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
	}

	@ExceptionHandler
	ProblemDetail urlInvalida(UrlDeWebhook.InvalidaException e) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
	}

	@ExceptionHandler
	ProblemDetail chaveReutilizada(ChaveReutilizadaException e) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT,
				"Esta Idempotency-Key já foi usada com outros dados.");
	}
}
