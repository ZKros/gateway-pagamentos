-- Partidas dobradas: cada lançamento tem débitos e créditos de mesmo total. Nada é alterado nem apagado;
-- um erro se corrige com outro lançamento.
CREATE TABLE lancamentos (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    loja_id       uuid        NOT NULL REFERENCES lojas (id),
    -- O Kafka pode repetir o evento; a venda entra uma vez só.
    cobranca_id   uuid        NOT NULL UNIQUE REFERENCES cobrancas (id),
    ocorrido_em   timestamptz NOT NULL,
    registrado_em timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX lancamentos_por_loja ON lancamentos (loja_id, id DESC);

CREATE TABLE partidas (
    lancamento_id  bigint NOT NULL REFERENCES lancamentos (id),
    -- A_RECEBER: o que o banco do comprador deve ao gateway. SALDO_LOJA: o que o gateway deve à loja.
    conta          text   NOT NULL CHECK (conta IN ('A_RECEBER', 'SALDO_LOJA', 'RECEITA_TARIFA')),
    tipo           text   NOT NULL CHECK (tipo IN ('DEBITO', 'CREDITO')),
    valor_centavos bigint NOT NULL CHECK (valor_centavos > 0),
    PRIMARY KEY (lancamento_id, conta)
);

CREATE FUNCTION conferir_equilibrio() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    lancamento bigint;
    debitos    bigint;
    creditos   bigint;
BEGIN
    IF TG_TABLE_NAME = 'lancamentos' THEN
        lancamento := NEW.id;
    ELSE
        lancamento := NEW.lancamento_id;
    END IF;
    SELECT coalesce(sum(valor_centavos) FILTER (WHERE tipo = 'DEBITO'), 0),
           coalesce(sum(valor_centavos) FILTER (WHERE tipo = 'CREDITO'), 0)
    INTO debitos, creditos
    FROM partidas WHERE lancamento_id = lancamento;
    IF debitos = 0 OR debitos <> creditos THEN
        RAISE EXCEPTION 'Lançamento % desequilibrado: débitos %, créditos %', lancamento, debitos, creditos
            USING ERRCODE = 'check_violation';
    END IF;
    RETURN NULL;
END $$;

-- Conferidos só no commit, quando todas as partidas já entraram.
CREATE CONSTRAINT TRIGGER lancamento_equilibrado AFTER INSERT ON lancamentos
    DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION conferir_equilibrio();
CREATE CONSTRAINT TRIGGER partida_equilibrada AFTER INSERT ON partidas
    DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION conferir_equilibrio();

CREATE FUNCTION recusar_alteracao() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'O livro-caixa não aceita %: faça outro lançamento', TG_OP USING ERRCODE = 'restrict_violation';
END $$;

CREATE TRIGGER lancamentos_imutaveis BEFORE UPDATE OR DELETE OR TRUNCATE ON lancamentos
    FOR EACH STATEMENT EXECUTE FUNCTION recusar_alteracao();
CREATE TRIGGER partidas_imutaveis BEFORE UPDATE OR DELETE OR TRUNCATE ON partidas
    FOR EACH STATEMENT EXECUTE FUNCTION recusar_alteracao();
