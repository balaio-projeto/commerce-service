package br.com.balaio.commerce.cart.application;

import static br.com.balaio.commerce.cart.application.SacolaException.Tipo.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

import br.com.balaio.commerce.cart.application.port.in.SacolaUseCase;
import br.com.balaio.commerce.cart.application.port.out.CotacaoSacola;
import br.com.balaio.commerce.cart.application.port.out.CotacaoSacola.Cotacao;
import br.com.balaio.commerce.cart.application.port.out.CotacaoSacola.ErroCotacao;
import br.com.balaio.commerce.cart.application.port.out.SacolaRepository;
import br.com.balaio.commerce.cart.domain.ItemSacola;
import br.com.balaio.commerce.order.domain.RegrasCheckout;
import org.springframework.stereotype.Service;

@Service
public class SacolaService implements SacolaUseCase {
    private final SacolaRepository sacolas;
    private final CotacaoSacola catalogo;

    public SacolaService(SacolaRepository sacolas, CotacaoSacola catalogo) {
        this.sacolas = sacolas;
        this.catalogo = catalogo;
    }

    @Override
    public List<ItemSacola> consultar(UUID comprador) {
        return sacolas.consultar(comprador);
    }

    @Override
    public Revalidacao revalidar(UUID comprador) {
        var resultado = new ArrayList<ItemRevalidado>();
        for (var item : sacolas.consultar(comprador)) {
            try {
                var cotacao = catalogo.cotarParaSacola(item.slug());
                if (!cotacaoValida(item, cotacao))
                    throw new SacolaException(CATALOGO_INDISPONIVEL, "Não foi possível confirmar os preços das peças agora. Tente novamente em alguns instantes.");
                resultado.add(item.quantidadeDisponivel(cotacao.disponibilidade())
                        && !RegrasCheckout.pecaDoProprioAtelie(comprador, cotacao.proprietarioId())
                        ? new ItemRevalidado(item.slug(), item.quantidade(), cotacao.preco(),
                                cotacao.disponibilidade(), "disponivel")
                        : indisponivel(item));
            } catch (ErroCotacao erro) {
                switch (erro.falha()) {
                    case PECA_INDISPONIVEL -> resultado.add(indisponivel(item));
                    case RESPOSTA_INVALIDA ->
                        throw new SacolaException(CATALOGO_INDISPONIVEL, "Não foi possível confirmar os preços das peças agora. Tente novamente em alguns instantes.");
                    case CATALOGO_INDISPONIVEL -> throw catalogoIndisponivel();
                }
            }
        }
        boolean podeProsseguir = !resultado.isEmpty() && resultado.stream()
                .allMatch(item -> "disponivel".equals(item.situacao()));
        return new Revalidacao(List.copyOf(resultado), podeProsseguir, Instant.now());
    }

    @Override
    public List<ItemSacola> substituir(UUID comprador, List<ItemSacola> itens) {
        if (itens == null || itens.size() > 20)
            throw new SacolaException(REQUISICAO_INVALIDA, "Não foi possível atualizar sua sacola. Confira as peças e tente novamente.");
        var slugs = new HashSet<String>();
        for (var item : itens) {
            if (item == null || !item.valido() || !slugs.add(item.slug()))
                throw new SacolaException(REQUISICAO_INVALIDA, "Há uma peça repetida ou inválida na lista. Revise sua sacola e tente novamente.");
            try {
                var cotacao = catalogo.cotarParaSacola(item.slug());
                if (!cotacaoValida(item, cotacao) || !item.quantidadeDisponivel(cotacao.disponibilidade()))
                    throw new SacolaException(PECA_INDISPONIVEL, "Esta peça não está disponível na quantidade escolhida. Ajuste a quantidade ou escolha outra peça.");
                if (RegrasCheckout.pecaDoProprioAtelie(comprador, cotacao.proprietarioId()))
                    throw new SacolaException(PECA_DO_PROPRIO_ATELIE, RegrasCheckout.MENSAGEM_PECA_DO_PROPRIO_ATELIE);
            } catch (ErroCotacao erro) {
                switch (erro.falha()) {
                    case PECA_INDISPONIVEL -> throw new SacolaException(PECA_INDISPONIVEL, "Esta peça não está mais disponível. Escolha outra peça ou fale com o artesão.");
                    case RESPOSTA_INVALIDA -> throw erro;
                    case CATALOGO_INDISPONIVEL -> throw catalogoIndisponivel();
                }
            }
        }
        return sacolas.substituir(comprador, itens);
    }

    private boolean cotacaoValida(ItemSacola item, Cotacao cotacao) {
        return cotacao != null && item.slug().equals(cotacao.slug()) && cotacao.preco() != null
                && cotacao.preco().signum() >= 0 && ItemSacola.disponibilidadeValida(cotacao.disponibilidade());
    }

    private ItemRevalidado indisponivel(ItemSacola item) {
        return new ItemRevalidado(item.slug(), item.quantidade(), null, "indisponivel", "indisponivel");
    }

    private SacolaException catalogoIndisponivel() {
        return new SacolaException(CATALOGO_INDISPONIVEL, "Não foi possível consultar as peças agora. Tente novamente em alguns instantes.");
    }
}
