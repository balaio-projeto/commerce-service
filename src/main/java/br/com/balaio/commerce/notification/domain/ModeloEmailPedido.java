package br.com.balaio.commerce.notification.domain;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ModeloEmailPedido {
    private ModeloEmailPedido() { }

    public record Aviso(String titulo, String mensagem, String link) { }

    public record Conteudo(String assunto, EmailBalaio email, Aviso aviso) { }

    public record Pedido(BigDecimal total, String rastreio, String transportadora, String motivo, String observacao,
            boolean presente, String mensagemPresente, boolean ocultarValores) {
        public Pedido(BigDecimal total, String rastreio, String transportadora, String motivo) {
            this(total, rastreio, transportadora, motivo, null, false, null, false);
        }

        private boolean temPedidoEspecial() {
            return presente || (observacao != null && !observacao.isBlank());
        }
    }

    private static final String ESTORNO = "Se o pagamento já tinha sido feito, solicitamos o estorno ao Mercado Pago. "
            + "O prazo para o valor retornar depende da forma de pagamento.";

    public static Conteudo compor(EnvioEmail envio, String nome, Pedido pedido) {
        String codigo = "#" + envio.pedido().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        String total = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR")).format(pedido.total());
        String linkPedido = envio.paraComprador() ? "/orders/" + envio.pedido() : "/dashboard";
        String ola = nome == null || nome.isBlank() ? "Olá." : "Olá, " + primeiroNome(nome) + ".";
        String motivo = pedido.motivo() == null || pedido.motivo().isBlank() ? null : pedido.motivo().trim();
        var detalhes = new ArrayList<EmailBalaio.Detalhe>();
        detalhes.add(new EmailBalaio.Detalhe("Pedido", codigo));
        detalhes.add(new EmailBalaio.Detalhe("Total", total));

        return switch (envio.evento() + ":" + envio.destinatario()) {
            case "pagamento_confirmado:comprador" -> conteudo("Pedido " + codigo + " confirmado",
                    "Seu pedido foi confirmado", List.of(ola + " Recebemos o pagamento do pedido " + codigo
                                    + " e ele está confirmado.",
                            "O artesão já foi avisado e vai começar a preparar suas peças. Você receberá um e-mail "
                                    + "a cada nova etapa: produção, envio e entrega."),
                    detalhes, "Acompanhar pedido", linkPedido,
                    new Aviso("Pagamento confirmado", "O pagamento do pedido " + codigo + " (" + total + ") foi confirmado.",
                            linkPedido));
            case "pagamento_confirmado:artesao" -> conteudo("Novo pedido " + codigo + " para o seu ateliê",
                    "Você tem um novo pedido", novoPedidoParaArtesao(ola, codigo, pedido),
                    comPedidoEspecial(detalhes, pedido), "Ver pedidos pendentes", linkPedido,
                    new Aviso("Novo pedido pago", "O pedido " + codigo + " (" + total
                            + ") foi pago. Aceite no painel para começar a produção.", linkPedido));
            case "falha_pagamento:comprador" -> conteudo("Pagamento do pedido " + codigo + " não aprovado",
                    "Pagamento não aprovado", List.of(ola + " O pagamento do pedido " + codigo
                            + " não foi aprovado pelo Mercado Pago e, por isso, o pedido foi encerrado.",
                            "Se ainda quiser as peças, faça um novo pedido e escolha outra forma de pagamento."),
                    detalhes, "Ver pedido", linkPedido,
                    new Aviso("Pagamento não aprovado", "O pagamento do pedido " + codigo + " não foi aprovado.", linkPedido));
            case "producao:comprador" -> conteudo("Pedido " + codigo + " em produção",
                    "Seu pedido está em produção", List.of(ola + " O artesão aceitou o pedido " + codigo
                            + " e começou a produção.", "Avisaremos você assim que o pedido for enviado."),
                    List.of(detalhes.getFirst()), "Acompanhar pedido", linkPedido,
                    new Aviso("Pedido em produção", "O artesão começou a produzir o pedido " + codigo + ".", linkPedido));
            case "enviado:comprador" -> {
                var envioDetalhes = new ArrayList<EmailBalaio.Detalhe>(List.of(detalhes.getFirst()));
                if (pedido.rastreio() != null) envioDetalhes.add(new EmailBalaio.Detalhe("Código de rastreio", pedido.rastreio()));
                if (pedido.transportadora() != null)
                    envioDetalhes.add(new EmailBalaio.Detalhe("Transportadora", pedido.transportadora()));
                yield conteudo("Pedido " + codigo + " enviado", "Seu pedido foi enviado",
                        List.of(ola + " O artesão enviou o pedido " + codigo + ".",
                                pedido.rastreio() == null
                                        ? "Acompanhe a entrega pela página do pedido."
                                        : "Use o código de rastreio abaixo para acompanhar a entrega."),
                        envioDetalhes, "Acompanhar entrega", linkPedido,
                        new Aviso("Pedido enviado", "O pedido " + codigo + " foi enviado"
                                + (pedido.rastreio() == null ? "." : ". Código de rastreio: " + pedido.rastreio() + "."),
                                linkPedido));
            }
            case "entregue:comprador" -> conteudo("Pedido " + codigo + " entregue", "Seu pedido foi entregue",
                    List.of(ola + " O pedido " + codigo + " foi entregue.",
                            "Conte como foi sua experiência. Sua avaliação ajuda outros compradores e valoriza "
                                    + "o trabalho do artesão.",
                            "Teve algum problema com a entrega? Fale com o artesão pela página do pedido."),
                    List.of(detalhes.getFirst()), "Avaliar compra", linkPedido + "/review",
                    new Aviso("Pedido entregue", "O pedido " + codigo + " foi entregue. Avalie sua compra.",
                            linkPedido + "/review"));
            case "recusado:comprador" -> conteudo("Pedido " + codigo + " recusado pelo artesão",
                    "O artesão recusou seu pedido",
                    comMotivo(List.of(ola + " O artesão não pôde aceitar o pedido " + codigo + "."), motivo, ESTORNO),
                    detalhes, "Ver pedido", linkPedido,
                    new Aviso("Pedido recusado", "O artesão recusou o pedido " + codigo + "."
                            + (motivo == null ? "" : " Motivo: " + motivo), linkPedido));
            case "cancelado:comprador" -> conteudo("Pedido " + codigo + " cancelado", "Seu pedido foi cancelado",
                    comMotivo(List.of(ola + " O pedido " + codigo + " foi cancelado."), motivo, ESTORNO),
                    detalhes, "Ver pedido", linkPedido,
                    new Aviso("Pedido cancelado", "O pedido " + codigo + " foi cancelado.", linkPedido));
            case "cancelado:artesao" -> conteudo("Pedido " + codigo + " cancelado", "Um pedido do seu ateliê foi cancelado",
                    comMotivo(List.of(ola + " O pedido " + codigo
                                    + " foi cancelado e não precisa mais ser produzido nem enviado."),
                            motivo, null),
                    detalhes, "Abrir painel do ateliê", linkPedido,
                    new Aviso("Pedido cancelado", "O pedido " + codigo + " foi cancelado. Não é preciso produzi-lo.",
                            linkPedido));
            case "reembolsado:comprador" -> conteudo("Reembolso do pedido " + codigo + " concluído", "Reembolso concluído",
                    comMotivo(List.of(ola + " O reembolso do pedido " + codigo + " foi concluído pelo Mercado Pago."), motivo,
                            "O prazo para o valor aparecer na sua conta ou fatura depende da forma de pagamento."),
                    detalhes, "Ver pedido", linkPedido,
                    new Aviso("Reembolso concluído", "O valor do pedido " + codigo + " (" + total + ") foi reembolsado.",
                            linkPedido));
            default -> throw new IllegalStateException("Evento de e-mail desconhecido.");
        };
    }

    private static Conteudo conteudo(String assunto, String titulo, List<String> paragrafos,
            List<EmailBalaio.Detalhe> detalhes, String acao, String link, Aviso aviso) {
        String assuntoCompleto = "Balaio · " + assunto;
        return new Conteudo(assuntoCompleto,
                new EmailBalaio(assuntoCompleto, aviso.mensagem(), titulo, paragrafos, detalhes, acao, link, null), aviso);
    }

    private static List<String> novoPedidoParaArtesao(String ola, String codigo, Pedido pedido) {
        var paragrafos = new ArrayList<String>();
        paragrafos.add(ola + " O pedido " + codigo + " foi pago e aguarda sua confirmação.");
        if (pedido.temPedidoEspecial())
            paragrafos.add("Quem comprou deixou instruções para este pedido. Confira os detalhes abaixo antes de aceitar.");
        paragrafos.add("Aceite o pedido no painel do ateliê para começar a produção. "
                + "Quem comprou será avisado assim que você aceitar.");
        return paragrafos;
    }

    private static List<EmailBalaio.Detalhe> comPedidoEspecial(List<EmailBalaio.Detalhe> detalhes, Pedido pedido) {
        var completos = new ArrayList<>(detalhes);
        if (pedido.observacao() != null && !pedido.observacao().isBlank())
            completos.add(new EmailBalaio.Detalhe("Observação de quem comprou", pedido.observacao().strip()));
        if (pedido.presente()) {
            completos.add(new EmailBalaio.Detalhe("Para presente", pedido.ocultarValores()
                    ? "Sim. Não inclua valores na embalagem." : "Sim"));
            if (pedido.mensagemPresente() != null && !pedido.mensagemPresente().isBlank())
                completos.add(new EmailBalaio.Detalhe("Mensagem do cartão", pedido.mensagemPresente().strip()));
        }
        return completos;
    }

    private static List<String> comMotivo(List<String> inicio, String motivo, String fim) {
        var paragrafos = new ArrayList<>(inicio);
        if (motivo != null) paragrafos.add("Motivo informado: " + motivo);
        if (fim != null) paragrafos.add(fim);
        return paragrafos;
    }

    private static String primeiroNome(String nome) {
        String limpo = nome.trim();
        int espaco = limpo.indexOf(' ');
        return espaco > 0 ? limpo.substring(0, espaco) : limpo;
    }
}
