ALTER TABLE pedidos ADD COLUMN observacao VARCHAR(500);
ALTER TABLE pedidos ADD COLUMN presente BOOLEAN NOT NULL DEFAULT false;
ALTER TABLE pedidos ADD COLUMN mensagem_presente VARCHAR(300);
ALTER TABLE pedidos ADD COLUMN ocultar_valores BOOLEAN NOT NULL DEFAULT false;

ALTER TABLE pedidos ADD CONSTRAINT ck_pedidos_observacao
    CHECK (observacao IS NULL OR btrim(observacao) <> '');
ALTER TABLE pedidos ADD CONSTRAINT ck_pedidos_mensagem_presente
    CHECK (mensagem_presente IS NULL OR btrim(mensagem_presente) <> '');
ALTER TABLE pedidos ADD CONSTRAINT ck_pedidos_presente
    CHECK (presente OR (mensagem_presente IS NULL AND NOT ocultar_valores));
