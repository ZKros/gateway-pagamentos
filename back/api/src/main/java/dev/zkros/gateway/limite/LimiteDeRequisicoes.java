package dev.zkros.gateway.limite;

import java.time.Duration;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/** Contador por loja e por minuto, no Redis para valer com várias instâncias da API. */
@Component
public class LimiteDeRequisicoes {

	private static final Logger log = LoggerFactory.getLogger(LimiteDeRequisicoes.class);

	private final StringRedisTemplate redis;
	private final int porMinuto;

	public LimiteDeRequisicoes(StringRedisTemplate redis, @Value("${gateway.limite-por-minuto}") int porMinuto) {
		this.redis = redis;
		this.porMinuto = porMinuto;
	}

	/** Sem Redis, libera: é melhor ficar sem limite por um tempo do que parar de cobrar. */
	public boolean permitir(UUID lojaId) {
		var chave = "limite:" + lojaId + ":" + System.currentTimeMillis() / 60_000;
		try {
			// O contador já nasce com validade: nunca sobra uma chave eterna.
			redis.opsForValue().setIfAbsent(chave, "0", Duration.ofMinutes(2));
			var total = redis.opsForValue().increment(chave);
			return total == null || total <= porMinuto;
		} catch (DataAccessException e) {
			log.warn("Redis indisponível, limite de requisições não aplicado: {}", e.getMessage());
			return true;
		}
	}
}
