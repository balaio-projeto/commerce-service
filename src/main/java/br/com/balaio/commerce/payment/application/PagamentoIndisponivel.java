package br.com.balaio.commerce.payment.application;

public class PagamentoIndisponivel extends RuntimeException {
    public PagamentoIndisponivel() {
        super("O pagamento está temporariamente indisponível. Tente novamente em alguns instantes.");
    }
}
