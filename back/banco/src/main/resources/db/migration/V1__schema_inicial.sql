CREATE TABLE lojas (
    id         uuid PRIMARY KEY,
    nome       text        NOT NULL,
    -- SHA-256 da chave de API. A chave em si nunca é gravada.
    chave_hash text        NOT NULL UNIQUE,
    criada_em  timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE cobrancas (
    id                 uuid PRIMARY KEY,
    loja_id            uuid        NOT NULL REFERENCES lojas (id),
    chave_idempotencia text        NOT NULL,
    hash_requisicao    text        NOT NULL,
    valor_centavos     bigint      NOT NULL CHECK (valor_centavos > 0),
    metodo             text        NOT NULL CHECK (metodo IN ('PIX', 'CARTAO')),
    descricao          text        NOT NULL,
    status             text        NOT NULL CHECK (status IN ('PENDENTE', 'APROVADA', 'RECUSADA')),
    motivo             text,
    criada_em          timestamptz NOT NULL,
    atualizada_em      timestamptz NOT NULL,
    -- A garantia contra cobrança em dobro. O cache no Redis só evita chegar até aqui.
    UNIQUE (loja_id, chave_idempotencia)
);

CREATE INDEX cobrancas_por_loja ON cobrancas (loja_id, criada_em DESC);

CREATE TABLE cobranca_eventos (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    cobranca_id uuid        NOT NULL REFERENCES cobrancas (id),
    status      text        NOT NULL,
    ocorrido_em timestamptz NOT NULL
);

CREATE INDEX eventos_por_cobranca ON cobranca_eventos (cobranca_id, id);

-- Eventos gravados na mesma transação da cobrança e publicados no Kafka depois.
CREATE TABLE outbox (
    id           bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    topico       text        NOT NULL,
    chave        text        NOT NULL,
    conteudo     text        NOT NULL,
    criado_em    timestamptz NOT NULL DEFAULT now(),
    publicado_em timestamptz
);

CREATE INDEX outbox_pendentes ON outbox (id) WHERE publicado_em IS NULL;
