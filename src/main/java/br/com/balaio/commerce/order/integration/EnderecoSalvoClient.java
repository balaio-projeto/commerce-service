package br.com.balaio.commerce.order.integration;

import java.time.Duration;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import br.com.balaio.commerce.order.application.PedidoException;
import br.com.balaio.commerce.order.application.port.out.EnderecoSalvo;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class EnderecoSalvoClient implements EnderecoSalvo {
    private final RestClient http;

    public EnderecoSalvoClient(RestClient.Builder builder, @Value("${balaio.profile-url}") String profileUrl) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(3));
        this.http = builder.baseUrl(profileUrl).requestFactory(factory).build();
    }

    @Override
    public Map<String, String> consultar(UUID id, String token) {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> resposta = http.get()
                    .uri("/api/v1/usuario/enderecos/{id}", id)
                    .headers(headers -> headers.setBearerAuth(token))
                    .retrieve().body(Map.class);
            if (resposta == null || !(resposta.get("dados") instanceof Map<?, ?> dados))
                throw new PedidoException(PedidoException.Tipo.PERFIL_INDISPONIVEL, "Não foi possível consultar seu endereço de entrega agora. Tente novamente em alguns instantes.");
            String rua = texto(dados.get("rua"));
            String cep = texto(dados.get("cep"));
            String bairroCompleto = texto(dados.get("bairro"));
            String[] partes = Arrays.stream(bairroCompleto.split(",")).map(String::trim).toArray(String[]::new);
            if (partes.length < 2)
                throw new PedidoException(PedidoException.Tipo.ENDERECO_INCOMPLETO,
                        "Complete a cidade e o estado do endereço de entrega antes de finalizar a compra.");
            String estado = partes[partes.length - 1].toUpperCase();
            String cidade = partes[partes.length - 2];
            String bairro = String.join(", ", Arrays.copyOf(partes, partes.length - 2));
            String numero = opcional(dados.get("numero"));
            String complemento = opcional(dados.get("complemento"));
            String logradouro = rua + (numero.isEmpty() ? "" : ", " + numero)
                    + (complemento.isEmpty() ? "" : " - " + complemento);
            return Map.of("cep", cep, "endereco", bairro.isBlank() ? logradouro : logradouro + ", " + bairro,
                    "cidade", cidade, "estado", estado);
        } catch (HttpClientErrorException.NotFound erro) {
            throw new PedidoException(PedidoException.Tipo.ENDERECO_NAO_ENCONTRADO, "Não encontramos o endereço de entrega escolhido. Selecione outro ou cadastre um novo.");
        } catch (HttpClientErrorException.Forbidden erro) {
            throw new PedidoException(PedidoException.Tipo.SEM_PERMISSAO, "Este endereço de entrega não está disponível para sua conta. Selecione outro endereço.");
        } catch (RestClientException erro) {
            throw new PedidoException(PedidoException.Tipo.PERFIL_INDISPONIVEL, "Não foi possível consultar seu endereço de entrega agora. Tente novamente em alguns instantes.");
        }
    }

    private String texto(Object valor) {
        if (!(valor instanceof String texto) || texto.isBlank())
            throw new PedidoException(PedidoException.Tipo.ENDERECO_INCOMPLETO, "Seu endereço de entrega está incompleto. Complete os dados antes de finalizar a compra.");
        return texto.trim();
    }

    private String opcional(Object valor) {
        return valor instanceof String texto ? texto.trim() : "";
    }
}
