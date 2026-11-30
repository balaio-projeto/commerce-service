package br.com.balaio.commerce.order.domain;

public record DetalhesCompra(String observacao, boolean presente, String mensagemPresente, boolean ocultarValores) {
    public static final int LIMITE_OBSERVACAO = 500;
    public static final int LIMITE_MENSAGEM_PRESENTE = 300;
    public static final DetalhesCompra NENHUM = new DetalhesCompra(null, false, null, false);

    public static DetalhesCompra normalizar(String observacao, Boolean presente, String mensagemPresente,
            Boolean ocultarValores) {
        boolean ehPresente = Boolean.TRUE.equals(presente);
        return new DetalhesCompra(texto(observacao), ehPresente, ehPresente ? texto(mensagemPresente) : null,
                ehPresente && Boolean.TRUE.equals(ocultarValores));
    }

    public boolean vazio() {
        return observacao == null && !presente;
    }

    public boolean observacaoValida() {
        return textoValido(observacao, LIMITE_OBSERVACAO);
    }

    public boolean presenteValido() {
        return textoValido(mensagemPresente, LIMITE_MENSAGEM_PRESENTE)
                && (presente || (mensagemPresente == null && !ocultarValores));
    }

    static boolean textoValido(String texto, int limite) {
        if (texto == null) return true;
        if (texto.isBlank() || texto.length() > limite) return false;
        return texto.codePoints().noneMatch(DetalhesCompra::caractereProibido);
    }

    private static boolean caractereProibido(int caractere) {
        if (caractere == '\n') return false;
        return Character.getType(caractere) == Character.CONTROL
                || (caractere >= 0x202A && caractere <= 0x202E)
                || (caractere >= 0x2066 && caractere <= 0x2069);
    }

    private static String texto(String valor) {
        if (valor == null) return null;
        String normalizado = valor.replace("\r\n", "\n").replace('\r', '\n').replace('\t', ' ').strip();
        return normalizado.isEmpty() ? null : normalizado;
    }
}
