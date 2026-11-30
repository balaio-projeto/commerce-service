package br.com.balaio.commerce.order;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import br.com.balaio.commerce.order.domain.DetalhesCompra;

class DetalhesCompraTest {

    @Test
    void textosEmBrancoViramAusentesEQuebrasDeLinhaSaoPadronizadas() {
        var detalhes = DetalhesCompra.normalizar("  Cor azul\r\nGravar: Ana\t ", true, "   ", true);

        assertThat(detalhes.observacao()).isEqualTo("Cor azul\nGravar: Ana");
        assertThat(detalhes.mensagemPresente()).isNull();
        assertThat(detalhes.presente()).isTrue();
        assertThat(detalhes.ocultarValores()).isTrue();
        assertThat(detalhes.observacaoValida()).isTrue();
        assertThat(detalhes.presenteValido()).isTrue();
    }

    @Test
    void semPresenteDescartaMensagemEOcultacaoDeValores() {
        var detalhes = DetalhesCompra.normalizar(null, false, "Feliz aniversário", true);

        assertThat(detalhes).isEqualTo(DetalhesCompra.NENHUM);
        assertThat(detalhes.vazio()).isTrue();
        assertThat(DetalhesCompra.normalizar(null, null, null, null).vazio()).isTrue();
    }

    @Test
    void respeitaOsLimitesDeTamanho() {
        assertThat(DetalhesCompra.normalizar("a".repeat(500), null, null, null).observacaoValida()).isTrue();
        assertThat(DetalhesCompra.normalizar("a".repeat(501), null, null, null).observacaoValida()).isFalse();
        assertThat(DetalhesCompra.normalizar(null, true, "b".repeat(300), false).presenteValido()).isTrue();
        assertThat(DetalhesCompra.normalizar(null, true, "b".repeat(301), false).presenteValido()).isFalse();
    }

    @Test
    void recusaCaracteresDeControleEInversaoDeTexto() {
        assertThat(DetalhesCompra.normalizar("cor\u0000azul", null, null, null).observacaoValida()).isFalse();
        assertThat(DetalhesCompra.normalizar("cor\u001Bazul", null, null, null).observacaoValida()).isFalse();
        assertThat(DetalhesCompra.normalizar(null, true, "oi" + (char) 0x202E + "aid", false).presenteValido()).isFalse();
        assertThat(DetalhesCompra.normalizar("Linha 1\nLinha 2 com acentuação e emoji 🎁", null, null, null)
                .observacaoValida()).isTrue();
    }

    @Test
    void presenteIncoerenteMontadoDiretamenteEhInvalido() {
        assertThat(new DetalhesCompra(null, false, "Mensagem", false).presenteValido()).isFalse();
        assertThat(new DetalhesCompra(null, false, null, true).presenteValido()).isFalse();
    }
}
