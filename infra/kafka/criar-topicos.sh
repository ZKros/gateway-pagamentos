#!/bin/sh
# Cria os tópicos e as filas de mensagens que falharam (-dlt). Pode rodar de novo sem problema.
set -eu

for topico in pagamentos.cobranca.criada.v1 pagamentos.cobranca.resultado.v1 pagamentos.cobranca.concluida.v1; do
  for nome in "$topico" "$topico-dlt"; do
    /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:9092 \
      --create --if-not-exists --topic "$nome" --partitions 3 --replication-factor 1
  done
done
