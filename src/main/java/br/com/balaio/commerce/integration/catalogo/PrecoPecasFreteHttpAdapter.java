package br.com.balaio.commerce.integration.catalogo;

import br.com.balaio.commerce.shipping.application.FreteException;
import br.com.balaio.commerce.shipping.application.port.out.PrecoPecasFrete;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;

@Component
public class PrecoPecasFreteHttpAdapter implements PrecoPecasFrete {
    private final CatalogoCliente catalogo;

    public PrecoPecasFreteHttpAdapter(CatalogoCliente catalogo) {
        this.catalogo = catalogo;
    }

    @Override
    public PecaFrete consultar(String slug) {
        try {
            var cotacao = catalogo.cotar(slug);
            return new PecaFrete(cotacao.preco(), cotacao.proprietarioId());
        } catch (HttpClientErrorException.NotFound | HttpClientErrorException.Conflict indisponivel) {
            throw new FreteException(FreteException.Tipo.PECA_INDISPONIVEL,
                    "Uma das peças não está mais disponível. Remova-a da sacola para calcular o frete.");
        } catch (RestClientException | IllegalArgumentException | IllegalStateException falha) {
            throw new FreteException(FreteException.Tipo.CATALOGO_INDISPONIVEL, "Não foi possível consultar as peças agora. Tente novamente em alguns instantes.");
        }
    }
}
