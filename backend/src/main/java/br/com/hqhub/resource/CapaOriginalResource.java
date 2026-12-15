package br.com.hqhub.resource;

import java.net.URI;
import java.util.Optional;

import br.com.hqhub.dto.EdicaoComicVineRespostaDTO;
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
                    .map(EdicaoComicVineRespostaDTO::urlImagem)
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

    private Optional<EdicaoComicVineRespostaDTO> buscarNaComicVine(Edicao edicao) {
        String idComicVine = edicao.getIdComicVine();
        if (idComicVine != null && idComicVine.matches("(?:4000-)?[0-9]+")) {
            return Optional.of(integracao.buscarDetalheEdicaoComicVine(idComicVine));
        }

        var data = edicao.getDataCobertura() != null ? edicao.getDataCobertura() : edicao.getDataPublicacao();
        return integracao.resolverEdicaoComicVineOriginal(edicao.getSerie().getTitulo(), edicao.getNumero(),
                data == null ? null : data.getYear(), edicao.getSerie().getEditora().getNome());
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
