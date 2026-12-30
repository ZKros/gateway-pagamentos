CREATE TABLE webhooks (
    loja_id       uuid PRIMARY KEY REFERENCES lojas (id),
    url           text        NOT NULL,
    -- Diferente da chave de API, não pode virar hash: é preciso dele para assinar cada envio.
    segredo       text        NOT NULL,
    atualizado_em timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE entregas (
    id                uuid PRIMARY KEY,
    loja_id           uuid        NOT NULL REFERENCES lojas (id),
    cobranca_id       uuid        NOT NULL REFERENCES cobrancas (id),
    tipo              text        NOT NULL,
    corpo             text        NOT NULL,
    status            text        NOT NULL DEFAULT 'PENDENTE' CHECK (status IN ('PENDENTE', 'ENTREGUE', 'FALHOU')),
    tentativas        int         NOT NULL DEFAULT 0,
    proxima_tentativa timestamptz NOT NULL DEFAULT now(),
    ultimo_erro       text,
    criada_em         timestamptz NOT NULL DEFAULT now(),
    entregue_em       timestamptz,
    -- O Kafka pode repetir o evento; a loja recebe um aviso só.
    UNIQUE (cobranca_id, tipo)
);

CREATE INDEX entregas_pendentes ON entregas (proxima_tentativa) WHERE status = 'PENDENTE';
CREATE INDEX entregas_por_loja ON entregas (loja_id, criada_em DESC);
