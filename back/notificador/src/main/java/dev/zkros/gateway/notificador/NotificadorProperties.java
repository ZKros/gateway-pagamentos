package dev.zkros.gateway.notificador;

import java.time.Duration;
import java.util.List;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("notificador")
record NotificadorProperties(Duration prazo, List<Duration> esperas, Set<String> hostsInternos) {
}
