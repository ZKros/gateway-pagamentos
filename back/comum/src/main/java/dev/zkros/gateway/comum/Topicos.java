package dev.zkros.gateway.comum;

/** Tópicos criados por infra/kafka/criar-topicos.sh. O "v1" muda quando o formato do evento quebrar. */
public final class Topicos {

	public static final String COBRANCA_CRIADA = "pagamentos.cobranca.criada.v1";
	public static final String COBRANCA_RESULTADO = "pagamentos.cobranca.resultado.v1";

	/** Publicado pela API só quando a cobrança muda de estado: nunca por um resultado repetido. */
	public static final String COBRANCA_CONCLUIDA = "pagamentos.cobranca.concluida.v1";

	/** Mensagens que falharam em todas as tentativas vão para "<tópico>-dlt". */
	public static final String SUFIXO_DLT = "-dlt";

	private Topicos() {
	}
}
