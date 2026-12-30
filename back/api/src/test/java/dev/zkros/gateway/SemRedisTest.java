package dev.zkros.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** O Redis fora do ar deixa a API mais lenta, mas não perde nem duplica cobrança. */
class SemRedisTest extends ApiTestBase {

	@DynamicPropertySource
	static void redisForaDoAr(DynamicPropertyRegistry registro) {
		registro.add("spring.data.redis.url", () -> "redis://localhost:1");
	}

	@Test
	void continuaCobrandoSemDuplicar() throws Exception {
		var primeira = criar("sem-redis", corpo(1000));
		var segunda = criar("sem-redis", corpo(1000));

		assertThat(primeira.statusCode()).isEqualTo(201);
		assertThat(segunda.statusCode()).isEqualTo(200);
		assertThat(segunda.body()).isEqualTo(primeira.body());
	}
}
