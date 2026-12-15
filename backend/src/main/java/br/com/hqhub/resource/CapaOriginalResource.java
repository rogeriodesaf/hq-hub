package br.com.hqhub.resource;

import java.net.URI;
import java.util.Optional;
import java.util.regex.Pattern;

import br.com.hqhub.entity.Edicao;
import br.com.hqhub.exception.RegraNegocioException;
import br.com.hqhub.repository.EdicaoRepository;
import br.com.hqhub.service.IntegracaoExternaService;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.core.Response;

@Path("/compartilhar/catalogo/capas-originais")
public class CapaOriginalResource {
    private static final Pattern URL_EDICAO_COMIC_VINE = Pattern.compile(
            "https?://(?:www\\.)?comicvine\\.(?:gamespot\\.com|com)/[^/?#]+/4000-([0-9]+)/?(?:[?#].*)?");

    private final EdicaoRepository edicoes;
    private final IntegracaoExternaService integracao;

    public CapaOriginalResource(EdicaoRepository edicoes, IntegracaoExternaService integracao) {
        this.edicoes = edicoes;
        this.integracao = integracao;
    }

    @GET
    @Path("/{id}")
    public Response obter(@PathParam("id") Long id) {
        try {
            return edicoes.buscarOriginalParaCapa(id)
                    .flatMap(this::buscarNaComicVine)
                    .flatMap(this::enderecoDeImagem)
                    .map(uri -> Response.temporaryRedirect(uri)
                            .header("Cache-Control", "public, max-age=3600").build())
                    .orElseGet(() -> Response.status(Response.Status.NOT_FOUND)
                            .header("Cache-Control", "public, max-age=300").build());
        } catch (RegraNegocioException e) {
            return Response.status(Response.Status.SERVICE_UNAVAILABLE)
                    .header("Cache-Control", "no-store").build();
        }
    }

    private Optional<String> buscarNaComicVine(Edicao edicao) {
        return identificarEdicaoNaComicVine(edicao)
                .map(integracao::buscarDetalheEdicaoComicVine)
                .map(detalhe -> detalhe.urlImagem())
                .filter(url -> !url.isBlank())
                .or(() -> buscarPorVolume(edicao));
    }

    private Optional<String> identificarEdicaoNaComicVine(Edicao edicao) {
        String idComicVine = edicao.getIdComicVine();
        if (idComicVine != null && idComicVine.matches("(?:4000-)?[0-9]+")) {
            return Optional.of(idComicVine);
        }
        if (edicao.getUrlComicVine() != null) {
            var url = URL_EDICAO_COMIC_VINE.matcher(edicao.getUrlComicVine().trim());
            if (url.matches()) {
                return Optional.of(url.group(1));
            }
        }
        String idExterno = edicao.getIdExterno();
        return "COMICVINE".equalsIgnoreCase(edicao.getFonteExterna())
                && idExterno != null && idExterno.matches("(?:4000-)?[0-9]+")
                        ? Optional.of(idExterno) : Optional.empty();
    }

    private Optional<String> buscarPorVolume(Edicao edicao) {
        var serie = edicao.getSerie();
        var data = edicao.getDataCobertura() != null ? edicao.getDataCobertura() : edicao.getDataPublicacao();
        return integracao.buscarCapaOriginalComicVine(serie.getTitulo(), edicao.getNumero(),
                serie.getEditora().getNome(), serie.getAnoInicio(), data == null ? null : data.getYear(),
                edicoes.buscarVolumeComicVineConfirmado(serie));
    }

    private Optional<URI> enderecoDeImagem(String url) {
        try {
            URI uri = URI.create(url);
            if ("https".equalsIgnoreCase(uri.getScheme())
                    && ("comicvine.gamespot.com".equalsIgnoreCase(uri.getHost())
                            || "comicvine1.cbsistatic.com".equalsIgnoreCase(uri.getHost()))
                    && uri.getUserInfo() == null && uri.getPort() == -1
                    && uri.getPath() != null && uri.getPath().startsWith("/a/uploads/")) {
                return Optional.of(uri);
            }
        } catch (IllegalArgumentException e) {
            // Uma URL inválida do provedor deve cair na capa reserva da interface.
        }
        return Optional.empty();
    }
}
