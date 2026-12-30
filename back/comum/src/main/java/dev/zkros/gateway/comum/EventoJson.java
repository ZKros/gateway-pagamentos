package dev.zkros.gateway.comum;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/** Formato dos eventos no Kafka. Campos desconhecidos são ignorados, para um serviço poder evoluir antes do outro. */
public final class EventoJson {

	private static final JsonMapper MAPPER = JsonMapper.builder()
			.disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
			.build();

	private EventoJson() {
	}

	public static String escrever(Object evento) {
		return MAPPER.writeValueAsString(evento);
	}

	public static <T> T ler(String json, Class<T> tipo) {
		return MAPPER.readValue(json, tipo);
	}
}
