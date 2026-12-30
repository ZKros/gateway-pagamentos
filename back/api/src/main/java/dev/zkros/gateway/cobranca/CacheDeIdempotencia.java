package dev.zkros.gateway.cobranca;

import dev.zkros.gateway.loja.Sha256;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Atalho para repetições: responde sem abrir transação no banco. Pode sumir a qualquer momento;
 * quem impede a cobrança em dobro é a restrição UNIQUE do PostgreSQL.
 */
@Component
class CacheDeIdempotencia {

	private static final Logger log = LoggerFactory.getLogger(CacheDeIdempotencia.class);
	private static final Duration VALIDADE = Duration.ofHours(24);

	private final StringRedisTemplate redis;
	private final JsonMapper json;

	CacheDeIdempotencia(StringRedisTemplate redis, JsonMapper json) {
		this.redis = redis;
		this.json = json;
	}

	Optional<RespostaGuardada> buscar(UUID lojaId, String chave) {
		try {
			return Optional.ofNullable(redis.opsForValue().get(nome(lojaId, chave)))
					.map(texto -> json.readValue(texto, RespostaGuardada.class));
		} catch (DataAccessException | JacksonException e) {
			log.warn("Cache de idempotência indisponível: {}", e.getMessage());
			return Optional.empty();
		}
	}

	void guardar(UUID lojaId, String chave, RespostaGuardada resposta) {
		try {
			redis.opsForValue().set(nome(lojaId, chave), json.writeValueAsString(resposta), VALIDADE);
		} catch (DataAccessException e) {
			log.warn("Cache de idempotência indisponível: {}", e.getMessage());
		}
	}

	private static String nome(UUID lojaId, String chave) {
		return "idempotencia:" + lojaId + ":" + Sha256.hex(chave);
	}
}
