package br.com.balaio.commerce.dashboard.domain;

public class PeriodoInvalido extends RuntimeException {
    public static final String CODIGO = "PERIODO_INVALIDO";

    public PeriodoInvalido() {
        super("Escolha um período de 7, 30 ou 90 dias, o mês atual ou um intervalo de datas de até 366 dias.");
    }

    public String codigo() {
        return CODIGO;
    }
}
