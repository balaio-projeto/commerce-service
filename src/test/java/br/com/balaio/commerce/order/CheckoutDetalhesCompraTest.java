package br.com.balaio.commerce.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import br.com.balaio.commerce.order.api.PedidoResponse;
import br.com.balaio.commerce.order.application.PedidoException;
import br.com.balaio.commerce.order.application.PedidoService;
import br.com.balaio.commerce.order.application.port.in.CheckoutPedidoUseCase.Checkout;
import br.com.balaio.commerce.order.application.port.in.CheckoutPedidoUseCase.Item;
import br.com.balaio.commerce.order.application.port.in.ConsultarPedidosUseCase.Entrega;
import br.com.balaio.commerce.order.application.port.in.ConsultarPedidosUseCase.Resumo;
import br.com.balaio.commerce.order.application.port.out.CatalogoPedidos;
import br.com.balaio.commerce.order.application.port.out.CuponsDoPedido;
import br.com.balaio.commerce.order.application.port.out.EnderecoSalvo;
import br.com.balaio.commerce.order.application.port.out.FretePedido;
import br.com.balaio.commerce.order.application.port.out.PedidoRepository;
import br.com.balaio.commerce.order.domain.DetalhesCompra;
import br.com.balaio.commerce.order.persistence.FingerprintCheckoutSha256;
import tools.jackson.databind.json.JsonMapper;

class CheckoutDetalhesCompraTest {
    private final PedidoRepository repositorio = mock(PedidoRepository.class);
    private final CatalogoPedidos catalogo = mock(CatalogoPedidos.class);
    private final FretePedido fretes = mock(FretePedido.class);
    private final CuponsDoPedido cupons = mock(CuponsDoPedido.class);
    private final TransactionTemplate transacoes = mock(TransactionTemplate.class);
    private final FingerprintCheckoutSha256 fingerprints = new FingerprintCheckoutSha256(JsonMapper.builder().build());
    private final PedidoService service = new PedidoService(repositorio, catalogo, mock(EnderecoSalvo.class), transacoes,
            fingerprints, fretes, cupons);
    private final UUID comprador = UUID.randomUUID();

    @BeforeEach
    @SuppressWarnings("unchecked")
    void prepararCheckout() {
        when(transacoes.execute(any())).thenAnswer(chamada ->
                ((TransactionCallback<Object>) chamada.getArgument(0)).doInTransaction(null));
        when(repositorio.buscarCheckoutSobLock(any(), anyString())).thenReturn(Optional.empty());
        when(catalogo.cotar("vaso")).thenReturn(new CatalogoPedidos.Cotacao(new BigDecimal("80.00"), "estoque",
                UUID.randomUUID()));
        when(fretes.reconhece("padrao")).thenReturn(true);
        when(fretes.escolher(eq("padrao"), anyString(), any(), any()))
                .thenReturn(new FretePedido.FreteEscolhido("padrao", new BigDecimal("20.00"), Map.of("nome", "Padrão")));
        when(cupons.avaliar(any(), any(), any(), any())).thenReturn(Optional.empty());
    }

    private Checkout checkout(DetalhesCompra detalhes) {
        return new Checkout(List.of(new Item("vaso", 1)), "padrao", "checkout_pro",
                Map.of("cep", "50000-000", "endereco", "Rua da Aurora, 10", "cidade", "Recife", "estado", "PE"),
                null, null, detalhes);
    }

    @Test
    void gravaObservacaoEPresenteNoPedidoCriado() {
        var detalhes = DetalhesCompra.normalizar("Gravar o nome Ana", true, "Feliz aniversário!", true);

        UUID id = service.checkout(checkout(detalhes), comprador, "chave-presente");

        verify(repositorio).registrarDetalhes(id, detalhes);
    }

    @Test
    void pedidoSemDetalhesNaoGravaNadaAlemDoCheckout() {
        UUID id = service.checkout(checkout(null), comprador, "chave-simples");

        verify(repositorio, never()).registrarDetalhes(eq(id), any());
    }

    @Test
    void observacaoLongaDemaisEhRecusadaAntesDeCotar() {
        var detalhes = DetalhesCompra.normalizar("a".repeat(501), null, null, null);

        assertThatThrownBy(() -> service.checkout(checkout(detalhes), comprador, "chave-longa"))
                .isInstanceOfSatisfying(PedidoException.class, erro -> {
                    assertThat(erro.tipo()).isEqualTo(PedidoException.Tipo.REQUISICAO_INVALIDA);
                    assertThat(erro.getMessage()).contains("observação", "500");
                });
        verifyNoInteractions(catalogo);
    }

    @Test
    void mensagemDoCartaoComControleEhRecusada() {
        var detalhes = DetalhesCompra.normalizar(null, true, "Oi\u0007", false);

        assertThatThrownBy(() -> service.checkout(checkout(detalhes), comprador, "chave-controle"))
                .isInstanceOfSatisfying(PedidoException.class, erro ->
                        assertThat(erro.getMessage()).contains("mensagem do cartão", "300"));
    }

    @Test
    void fingerprintSemDetalhesContinuaIgualEComDetalhesMuda() {
        String semDetalhes = fingerprints.calcular(checkout(null));

        assertThat(fingerprints.calcular(checkout(DetalhesCompra.NENHUM))).isEqualTo(semDetalhes);
        assertThat(fingerprints.calcular(new Checkout(checkout(null).itens(), "padrao", "checkout_pro",
                checkout(null).endereco()))).isEqualTo(semDetalhes);
        assertThat(fingerprints.calcular(checkout(DetalhesCompra.normalizar("Cor azul", null, null, null))))
                .isNotEqualTo(semDetalhes);
        assertThat(fingerprints.calcular(checkout(DetalhesCompra.normalizar(null, true, null, false))))
                .isNotEqualTo(semDetalhes);
    }

    @Test
    void respostaDoPedidoExpoeObservacaoEPresente() {
        var detalhes = DetalhesCompra.normalizar("Entregar à tarde", true, "Com carinho", true);
        var resumo = new Resumo(UUID.randomUUID(), comprador, UUID.randomUUID(), "vaso", OffsetDateTime.now(),
                "confirmado", new BigDecimal("100.00"), null, false, List.of(), List.of(),
                new Entrega(new BigDecimal("20.00"), null, null, null, null, null), null, detalhes);

        var resposta = PedidoResponse.de(resumo);

        assertThat(resposta.observacao()).isEqualTo("Entregar à tarde");
        assertThat(resposta.ehPresente()).isTrue();
        assertThat(resposta.mensagemPresente()).isEqualTo("Com carinho");
        assertThat(resposta.ocultarValores()).isTrue();
        assertThat(PedidoResponse.de(new Resumo(resumo.id(), comprador, resumo.artesaoId(), "vaso",
                resumo.criadoEm(), "confirmado", resumo.total(), null, false, List.of(), List.of(), resumo.entrega()))
                .ehPresente()).isFalse();
    }
}
