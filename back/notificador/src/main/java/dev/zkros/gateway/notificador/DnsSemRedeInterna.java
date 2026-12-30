package dev.zkros.gateway.notificador;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Set;
import org.apache.hc.client5.http.DnsResolver;
import org.apache.hc.client5.http.SystemDefaultDnsResolver;

/**
 * Impede que uma loja use o webhook para alcançar a rede interna (SSRF). A conferência é feita no IP
 * usado na conexão, e não antes: assim não adianta o DNS responder uma coisa e depois outra.
 */
class DnsSemRedeInterna implements DnsResolver {

	static class BloqueadoException extends UnknownHostException {
		BloqueadoException(String host) {
			super(host);
		}
	}

	private final Set<String> hostsInternos;

	DnsSemRedeInterna(Set<String> hostsInternos) {
		this.hostsInternos = hostsInternos;
	}

	@Override
	public InetAddress[] resolve(String host) throws UnknownHostException {
		var enderecos = SystemDefaultDnsResolver.INSTANCE.resolve(host);
		if (!hostsInternos.contains(host)) {
			for (var endereco : enderecos) {
				if (!publico(endereco)) {
					throw new BloqueadoException(host);
				}
			}
		}
		return enderecos;
	}

	@Override
	public String resolveCanonicalHostname(String host) throws UnknownHostException {
		return SystemDefaultDnsResolver.INSTANCE.resolveCanonicalHostname(host);
	}

	static boolean publico(InetAddress e) {
		if (e.isAnyLocalAddress() || e.isLoopbackAddress() || e.isLinkLocalAddress() || e.isSiteLocalAddress()
				|| e.isMulticastAddress()) {
			return false;
		}
		var b = e.getAddress();
		int b0 = b[0] & 0xff;
		int b1 = b[1] & 0xff;
		if (e instanceof Inet6Address) {
			// Só a faixa pública 2000::/3, menos os túneis que escondem um IPv4 (6to4 e Teredo).
			var tunel = b0 == 0x20 && b1 == 0x02 || b0 == 0x20 && b1 == 0x01 && b[2] == 0 && b[3] == 0;
			return (b0 & 0xe0) == 0x20 && !tunel;
		}
		return !(b0 == 0 // esta rede
				|| b0 == 100 && (b1 & 0xc0) == 64 // CGNAT
				|| b0 == 192 && b1 == 0 && b[2] == 0 // uso do IETF
				|| b0 == 198 && (b1 & 0xfe) == 18 // testes de desempenho
				|| b0 >= 240); // reservado
	}
}
