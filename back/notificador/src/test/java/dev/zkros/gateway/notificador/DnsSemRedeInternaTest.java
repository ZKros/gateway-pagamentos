package dev.zkros.gateway.notificador;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetAddress;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class DnsSemRedeInternaTest {

	@ParameterizedTest
	@ValueSource(strings = {"127.0.0.1", "127.9.9.9", "0.0.0.0", "0.1.2.3", "10.0.0.1", "172.16.0.1", "172.31.255.255",
			"192.168.1.1", "169.254.169.254", "100.64.0.1", "100.127.0.1", "192.0.0.8", "198.18.0.1", "198.19.0.1",
			"224.0.0.1", "240.0.0.1", "255.255.255.255", "::1", "::", "fe80::1", "fc00::1", "fd12::1", "ff02::1",
			"::ffff:127.0.0.1", "::ffff:10.0.0.1", "64:ff9b::7f00:1", "2002:7f00:1::", "2001:0:1::"})
	void bloqueiaEnderecosInternos(String ip) throws Exception {
		assertThat(DnsSemRedeInterna.publico(InetAddress.getByName(ip))).isFalse();
	}

	@ParameterizedTest
	@ValueSource(strings = {"8.8.8.8", "1.1.1.1", "172.15.0.1", "172.32.0.1", "100.63.0.1", "100.128.0.1",
			"192.0.1.1", "198.17.0.1", "198.20.0.1", "2606:4700:4700::1111", "2001:4860:4860::8888"})
	void liberaEnderecosPublicos(String ip) throws Exception {
		assertThat(DnsSemRedeInterna.publico(InetAddress.getByName(ip))).isTrue();
	}
}
