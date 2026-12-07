package br.com.hqhub.resource;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import br.com.hqhub.dto.PrecoLojaDTO;
import br.com.hqhub.entity.Edicao;
import br.com.hqhub.entity.LinkEdicao;
import br.com.hqhub.entity.TipoLinkEdicao;
import br.com.hqhub.repository.EdicaoRepository;
import br.com.hqhub.repository.LinkEdicaoRepository;
import br.com.hqhub.service.PrecoProdutoService;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.CacheControl;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

@Path("/catalogo-publico/edicoes")
public class PrecoLojaResource {

    private final EdicaoRepository edicoes;
    private final LinkEdicaoRepository links;
    private final PrecoProdutoService precos;

    public PrecoLojaResource(EdicaoRepository edicoes, LinkEdicaoRepository links, PrecoProdutoService precos) {
        this.edicoes = edicoes;
        this.links = links;
        this.precos = precos;
    }

    @GET
    @Path("/{id}/precos")
    public Response consultar(@PathParam("id") Long id) {
        Edicao edicao = edicoes.findByIdOptional(id)
                .orElseThrow(() -> new WebApplicationException(Response.Status.NOT_FOUND));
        List<PrecoLojaDTO> encontrados = links.list("edicao.id", id).stream()
                .filter(link -> link.getTipo() == TipoLinkEdicao.COMPRA || link.getTipo() == TipoLinkEdicao.AMAZON)
                .sorted(Comparator.comparingInt(this::prioridadeConsulta))
                .limit(8)
                .map(link -> precos.consultar(edicao, link))
                .flatMap(java.util.Optional::stream)
                .toList();
        CacheControl cache = new CacheControl();
        cache.setMaxAge(600);
        return Response.ok(encontrados, MediaType.APPLICATION_JSON).cacheControl(cache).build();
    }

    private int prioridadeConsulta(LinkEdicao link) {
        if (link.getTipo() == TipoLinkEdicao.AMAZON) return 0;
        String url = link.getUrl() == null ? "" : link.getUrl().toLowerCase(Locale.ROOT);
        return url.contains("panini.com.br") ? 1 : 2;
    }
}
