package br.com.balaio.commerce.order.domain;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record Pedido(UUID id, UUID comprador, UUID artesao, String estado, String encerramento,
        String motivo, BigDecimal frete, BigDecimal total, OffsetDateTime criadoEm,
        String rastreio, String transportadora, FreteContratado freteContratado, DetalhesCompra detalhes) {
    public Pedido {
        detalhes = detalhes == null ? DetalhesCompra.NENHUM : detalhes;
    }

    public Pedido(UUID id, UUID comprador, UUID artesao, String estado, String encerramento, String motivo,
            BigDecimal frete, BigDecimal total, OffsetDateTime criadoEm, String rastreio, String transportadora,
            FreteContratado freteContratado) {
        this(id, comprador, artesao, estado, encerramento, motivo, frete, total, criadoEm, rastreio, transportadora,
                freteContratado, null);
    }
}
