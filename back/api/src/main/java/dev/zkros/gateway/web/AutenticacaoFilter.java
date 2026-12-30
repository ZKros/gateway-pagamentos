package dev.zkros.gateway.web;

import dev.zkros.gateway.limite.LimiteDeRequisicoes;
import dev.zkros.gateway.loja.Loja;
import dev.zkros.gateway.loja.LojaRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Toda rota exige a chave da loja, menos o health check. Rota nova já nasce protegida. */
@Component
class AutenticacaoFilter extends OncePerRequestFilter {

	static final String LOJA = "gateway.loja";

	private static final Logger log = LoggerFactory.getLogger("seguranca");
	private static final String PREFIXO = "Bearer ";

	private final LojaRepository lojas;
	private final LimiteDeRequisicoes limite;

	AutenticacaoFilter(LojaRepository lojas, LimiteDeRequisicoes limite) {
		this.lojas = lojas;
		this.limite = limite;
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return request.getRequestURI().equals("/actuator/health");
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		response.setHeader("X-Content-Type-Options", "nosniff");
		response.setHeader("Cache-Control", "no-store");

		var loja = autenticar(request);
		if (loja.isEmpty()) {
			log.warn("Chave de API ausente ou inválida, ip={}", request.getRemoteAddr());
			response.setHeader("WWW-Authenticate", "Bearer");
			recusar(response, 401, "Chave de API ausente ou inválida.");
			return;
		}
		if (!limite.permitir(loja.get().id())) {
			log.warn("Limite de requisições excedido, loja={}", loja.get().id());
			response.setHeader("Retry-After", "60");
			recusar(response, 429, "Muitas requisições. Tente de novo em um minuto.");
			return;
		}
		request.setAttribute(LOJA, loja.get());
		chain.doFilter(request, response);
	}

	private Optional<Loja> autenticar(HttpServletRequest request) {
		var cabecalho = request.getHeader("Authorization");
		if (cabecalho == null || !cabecalho.startsWith(PREFIXO)) {
			return Optional.empty();
		}
		return lojas.porChave(cabecalho.substring(PREFIXO.length()).trim());
	}

	private static void recusar(HttpServletResponse response, int status, String detalhe) throws IOException {
		response.setStatus(status);
		response.setContentType("application/problem+json");
		response.setCharacterEncoding(StandardCharsets.UTF_8.name());
		response.getWriter().write("{\"status\":%d,\"detail\":\"%s\"}".formatted(status, detalhe));
	}
}
