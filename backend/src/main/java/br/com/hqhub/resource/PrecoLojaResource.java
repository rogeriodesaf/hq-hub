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
import br.com.hqhub.service.OmnibusNinjaService;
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
    private final OmnibusNinjaService omnibus;

    public PrecoLojaResource(EdicaoRepository edicoes, LinkEdicaoRepository links, PrecoProdutoService precos,
            OmnibusNinjaService omnibus) {
        this.edicoes = edicoes;
        this.links = links;
        this.precos = precos;
        this.omnibus = omnibus;
    }

    @GET
    @Path("/{id}/precos/omnibus-ninja")
    public Response consultarOmnibusNinja(@PathParam("id") Long id) {
        Edicao edicao = edicoes.findByIdOptional(id)
                .orElseThrow(() -> new WebApplicationException(Response.Status.NOT_FOUND));
        List<String> referencias = links.list("edicao.id = ?1 and tipo = ?2", id, TipoLinkEdicao.REFERENCIA)
                .stream().map(LinkEdicao::getUrl).filter(omnibus::referenciaValida).distinct().toList();
        List<OmnibusNinjaService.Oferta> ofertas = referencias.size() > 1 ? List.of()
                : omnibus.consultar(referencias.isEmpty() ? null : referencias.getFirst(), edicao.getCodigoBarras(),
                        edicao.getSerie() == null ? null : edicao.getSerie().getTitulo());
        return Response.ok(ofertas, MediaType.APPLICATION_JSON)
                .header("Cache-Control", "public, max-age=600").build();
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
