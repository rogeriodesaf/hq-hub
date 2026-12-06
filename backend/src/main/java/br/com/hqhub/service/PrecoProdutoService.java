package br.com.hqhub.service;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.text.Normalizer;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import br.com.hqhub.dto.PrecoLojaDTO;
import br.com.hqhub.entity.Edicao;
import br.com.hqhub.entity.LinkEdicao;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

@ApplicationScoped
public class PrecoProdutoService {

    private static final Pattern JSON_LD = Pattern.compile(
            "<script\\b[^>]*\\btype\\s*=\\s*['\"]application/ld\\+json['\"][^>]*>(.*?)</script>",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Map<String, String> LOJAS = Map.ofEntries(
            Map.entry("www.comix.com.br", "Comix Book Shop"),
            Map.entry("comix.com.br", "Comix Book Shop"),
            Map.entry("www.mundosinfinitos.com.br", "Mundos Infinitos"),
            Map.entry("mundosinfinitos.com.br", "Mundos Infinitos"),
            Map.entry("www.magazineluiza.com.br", "Magazine Luiza"),
            Map.entry("m.magazineluiza.com.br", "Magazine Luiza"),
            Map.entry("lojasebocultural.com.br", "Sebo Cultural"),
            Map.entry("www.lojasebocultural.com.br", "Sebo Cultural"),
            Map.entry("www.mercadolivre.com.br", "Mercado Livre"),
            Map.entry("mercadolivre.com.br", "Mercado Livre"),
            Map.entry("www.amazon.com.br", "Amazon"),
            Map.entry("amazon.com.br", "Amazon"),
            Map.entry("www.panini.com.br", "Panini"),
            Map.entry("panini.com.br", "Panini"),
            Map.entry("www.pipocaenanquim.com.br", "Pipoca & Nanquim"),
            Map.entry("pipocaenanquim.com.br", "Pipoca & Nanquim"));
    private static final Duration CACHE_POSITIVO = Duration.ofMinutes(30);
    private static final Duration CACHE_NEGATIVO = Duration.ofMinutes(10);

    private final ObjectMapper json;
    private final HttpClient http;
    private final ConcurrentHashMap<String, Cache> cache = new ConcurrentHashMap<>();

    @Inject
    public PrecoProdutoService(ObjectMapper json) {
        this(json, HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(4))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build());
    }

    PrecoProdutoService(ObjectMapper json, HttpClient http) {
        this.json = json;
        this.http = http;
    }

    public Optional<PrecoLojaDTO> consultar(Edicao edicao, LinkEdicao link) {
        URI uri;
        try {
            uri = URI.create(link.getUrl());
        } catch (RuntimeException erro) {
            return Optional.empty();
        }
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                || uri.getUserInfo() != null || (uri.getPort() != -1 && uri.getPort() != 443)
                || !LOJAS.containsKey(uri.getHost().toLowerCase(Locale.ROOT))
                || uri.getPath() == null || uri.getPath().length() < 8
                || uri.getPath().matches("(?i).*(/busca|/search|/catalogsearch).*")) {
            return Optional.empty();
        }
        String chave = edicao.getId() + "|" + uri;
        Instant agora = Instant.now();
        Cache armazenado = cache.get(chave);
        if (armazenado != null && armazenado.validade().isAfter(agora)) return armazenado.preco();
        if (cache.size() > 2000) cache.clear();
        return cache.compute(chave, (ignorado, atual) -> {
            Instant consulta = Instant.now();
            if (atual != null && atual.validade().isAfter(consulta)) return atual;
            Optional<PrecoLojaDTO> preco = consultarSite(edicao, link, uri, consulta);
            return new Cache(preco, consulta.plus(preco.isPresent() ? CACHE_POSITIVO : CACHE_NEGATIVO));
        }).preco();
    }

    private Optional<PrecoLojaDTO> consultarSite(Edicao edicao, LinkEdicao link, URI uri, Instant consulta) {
        try {
            HttpRequest pedido = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(5))
                    .header("Accept", "text/html")
                    .header("User-Agent", "ColecionaHQ/1.0 (https://hqhub.space)")
                    .GET().build();
            HttpResponse<String> resposta = http.send(pedido, HttpResponse.BodyHandlers.ofString());
            if (resposta.statusCode() != 200 || resposta.body().length() > 2_000_000) return Optional.empty();
            return extrairPreco(resposta.body(), edicao.getCodigoBarras(), edicao.getSerie().getTitulo(),
                    edicao.getTitulo(), edicao.getNumero())
                    .map(preco -> new PrecoLojaDTO(link.getId(), LOJAS.get(uri.getHost().toLowerCase(Locale.ROOT)),
                            link.getUrl(), preco, consulta));
        } catch (Exception erro) {
            // Sites que bloqueiam consulta automatica nao geram uma cotacao nem expõem dados no log.
            return Optional.empty();
        }
    }

    Optional<BigDecimal> extrairPreco(String html, String codigoBarras, String tituloSerie,
            String tituloEdicao, String numero) {
        Matcher blocos = JSON_LD.matcher(html);
        while (blocos.find()) {
            try {
                JsonNode produto = encontrarProduto(json.readTree(blocos.group(1)), 0,
                        codigoBarras, tituloSerie, tituloEdicao, numero);
                if (produto == null) continue;
                JsonNode ofertas = produto.path("offers");
                if (ofertas.isArray()) {
                    for (JsonNode oferta : ofertas) {
                        Optional<BigDecimal> preco = precoDaOferta(oferta);
                        if (preco.isPresent()) return preco;
                    }
                } else {
                    Optional<BigDecimal> preco = precoDaOferta(ofertas);
                    if (preco.isPresent()) return preco;
                }
            } catch (Exception erro) {
                // Metadados invalidos nao podem ser tratados como um preco confirmado.
            }
        }
        return Optional.empty();
    }

    private Optional<BigDecimal> precoDaOferta(JsonNode oferta) {
        String disponibilidade = oferta.path("availability").asText("");
        String moeda = oferta.path("priceCurrency").asText("");
        if (!disponibilidade.endsWith("/InStock") || !"BRL".equalsIgnoreCase(moeda)) return Optional.empty();
        BigDecimal preco = new BigDecimal(oferta.path("price").asText("0"));
        return preco.signum() > 0 ? Optional.of(preco) : Optional.empty();
    }

    private JsonNode encontrarProduto(JsonNode no, int profundidade, String codigoBarras,
            String tituloSerie, String tituloEdicao, String numero) {
        if (no == null || profundidade > 6) return null;
        JsonNode tipos = no.path("@type");
        boolean produto = "Product".equalsIgnoreCase(tipos.asText());
        if (tipos.isArray()) {
            for (JsonNode tipo : tipos) produto |= "Product".equalsIgnoreCase(tipo.asText());
        }
        if (produto && mesmaEdicao(no, codigoBarras, tituloSerie, tituloEdicao, numero)) return no;
        for (JsonNode filho : no) {
            JsonNode encontrado = encontrarProduto(filho, profundidade + 1,
                    codigoBarras, tituloSerie, tituloEdicao, numero);
            if (encontrado != null) return encontrado;
        }
        return null;
    }

    private boolean mesmaEdicao(JsonNode produto, String codigo, String serie, String titulo, String numero) {
        String codigoNormalizado = digitos(codigo);
        if (codigoNormalizado.length() >= 8) {
            return codigoNormalizado.equals(digitos(produto.path("sku").asText()))
                    || codigoNormalizado.equals(digitos(produto.path("gtin13").asText()))
                    || codigoNormalizado.equals(digitos(produto.path("isbn").asText()));
        }
        String nome = normalizarTitulo(produto.path("name").asText());
        return !nome.isEmpty() && (nome.equals(normalizarTitulo(serie + " " + numero))
                || nome.equals(normalizarTitulo(titulo + " " + numero)));
    }

    private String digitos(String texto) {
        return texto == null ? "" : texto.replaceAll("\\D", "");
    }

    private String normalizarTitulo(String titulo) {
        if (titulo == null) return "";
        String texto = Normalizer.normalize(titulo, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT)
                .replaceAll("\\b(vol|volume|n|numero)\\b", " ")
                .replaceAll("[^a-z0-9]+", " ").trim();
        StringBuilder resultado = new StringBuilder();
        for (String parte : texto.split(" +")) {
            if (parte.isEmpty()) continue;
            if (resultado.length() > 0) resultado.append(' ');
            resultado.append(parte.replaceFirst("^0+(?=\\d)", ""));
        }
        return resultado.toString();
    }

    private record Cache(Optional<PrecoLojaDTO> preco, Instant validade) {
    }
}
