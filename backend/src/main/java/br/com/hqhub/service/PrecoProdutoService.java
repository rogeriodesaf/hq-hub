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
    private static final Pattern PAGE_TITLE = Pattern.compile(
            "(?is)<(?:title|h1)\\b[^>]*>(.*?)</(?:title|h1)\\s*>|"
                    + "<[^>]*\\bid\\s*=\\s*['\"]productTitle['\"][^>]*>(.*?)</[^>]+>");
    private static final Pattern PRICE_SCOPE = Pattern.compile(
            "(?is)<([a-z][a-z0-9]*)\\b(?=[^>]*\\bid\\s*=\\s*['\"]"
                    + "(?:buybox-top-container|corePriceDisplay_desktop_feature_div|apex_desktop|"
                    + "price_inside_buybox|tmmSwatches|product-info-main|product-info-price|price-box)['\"]"
                    + "|(?=[^>]*\\bclass\\s*=\\s*['\"][^'\"]*"
                    + "(?:product-info-main|product-info-price|price-box|productView)[^'\"]*['\"]))[^>]*>");
    private static final Pattern VISIBLE_PRICE = Pattern.compile(
            "(?is)<(?:span|div|p)\\b([^>]*\\bclass\\s*=\\s*['\"][^'\"]*"
                    + "(?:a-offscreen|price)[^'\"]*['\"][^>]*)>(.*?)</(?:span|div|p)\\s*>");
    private static final Pattern BRL_AMOUNT = Pattern.compile(
            "(?i)R\\s*\\$\\s*([0-9.]+,[0-9]{2}|[0-9]+\\.[0-9]{2})");
    private static final Pattern NON_PRODUCT_PAGE = Pattern.compile(
            "(?is)(captcha|robot check|sorry, we just need to make sure|access denied)");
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
    private final AmazonCreatorsApiClient amazon;
    private final ConcurrentHashMap<String, Cache> cache = new ConcurrentHashMap<>();

    @Inject
    public PrecoProdutoService(ObjectMapper json, AmazonCreatorsApiClient amazon) {
        this(json, HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(4))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build(), amazon);
    }

    PrecoProdutoService(ObjectMapper json) {
        this(json, HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(4))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build(), null);
    }

    PrecoProdutoService(ObjectMapper json, HttpClient http) {
        this(json, http, null);
    }

    PrecoProdutoService(ObjectMapper json, HttpClient http, AmazonCreatorsApiClient amazon) {
        this.json = json;
        this.http = http;
        this.amazon = amazon;
    }

    public Optional<PrecoLojaDTO> consultar(Edicao edicao, LinkEdicao link) {
        URI uri;
        try {
            uri = URI.create(link.getUrl());
        } catch (RuntimeException erro) {
            return Optional.empty();
        }
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                || uri.getUserInfo() != null || (uri.getPort() != -1 && uri.getPort() != 443)
                || !LOJAS.containsKey(host)
                || uri.getPath() == null || uri.getPath().length() < 8) {
            return Optional.empty();
        }
        if (host.equals("amazon.com.br") || host.equals("www.amazon.com.br")) {
            Optional<PrecoLojaDTO> precoApi = amazon == null
                    ? Optional.empty() : amazon.consultar(edicao, link);
            if (precoApi.isPresent()) return precoApi;
            if (AmazonCreatorsApiClient.extrairAsin(link.getUrl()).isEmpty()) return Optional.empty();
            return consultarPaginaPublica(edicao, link, uri);
        }
        if (uri.getPath().matches("(?i).*(/busca|/search|/catalogsearch).*")) return Optional.empty();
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
            Optional<BigDecimal> preco = extrairPrecoCatalogo(resposta.body(), edicao.getCodigoBarras(),
                    edicao.getSerie() == null ? null : edicao.getSerie().getTitulo(),
                    edicao.getTitulo(), edicao.getNumero());
            return preco
                    .map(valor -> new PrecoLojaDTO(link.getId(), LOJAS.get(uri.getHost().toLowerCase(Locale.ROOT)),
                            link.getUrl(), valor, consulta));
        } catch (Exception erro) {
            // Sites que bloqueiam consulta automatica nao geram uma cotacao nem expõem dados no log.
            return Optional.empty();
        }
    }

    Optional<BigDecimal> extrairPrecoCatalogo(String html, String codigoBarras, String tituloSerie,
            String tituloEdicao, String numero) {
        Optional<BigDecimal> preco = extrairPreco(html, codigoBarras, tituloSerie, tituloEdicao, numero);
        if (preco.isPresent()) return preco;

        Optional<BigDecimal> precoPorTitulo = extrairPreco(html, null, tituloSerie, tituloEdicao, numero);
        if (precoPorTitulo.isPresent()) return precoPorTitulo;
        return extrairPrecoVisivel(html, tituloSerie, tituloEdicao, numero);
    }

    private Optional<BigDecimal> extrairPrecoVisivel(String html, String tituloSerie,
            String tituloEdicao, String numero) {
        if (NON_PRODUCT_PAGE.matcher(html).find() || !tituloCorrespondePagina(html, tituloSerie, tituloEdicao, numero)) {
            return Optional.empty();
        }

        BigDecimal menorPreco = null;
        for (String escopo : escoposDePreco(html)) {
            String conteudoVisivel = escopo.replaceAll("(?is)<script\\b[^>]*>.*?</script>", " ")
                    .replaceAll("(?is)<style\\b[^>]*>.*?</style>", " ")
                    .replaceAll("(?is)<!--.*?-->", " ");
            Matcher elementosPreco = VISIBLE_PRICE.matcher(conteudoVisivel);
            while (elementosPreco.find()) {
                String atributos = elementosPreco.group(1).toLowerCase(Locale.ROOT);
                if (atributos.matches("(?s).*(a-text-price|old-price|price-old|list-price|was-price).*")) continue;
                String textoPreco = decodificarEntidades(removerTags(elementosPreco.group(2)));
                Matcher valor = BRL_AMOUNT.matcher(textoPreco);
                while (valor.find()) {
                    try {
                        String normalizado = valor.group(1).contains(",")
                                ? valor.group(1).replace(".", "").replace(',', '.')
                                : valor.group(1);
                        BigDecimal preco = new BigDecimal(normalizado);
                        if (preco.signum() > 0 && (menorPreco == null || preco.compareTo(menorPreco) < 0)) {
                            menorPreco = preco;
                        }
                    } catch (NumberFormatException erro) {
                        // Um texto de preço malformado não é uma oferta confirmada.
                    }
                }
            }
        }
        return Optional.ofNullable(menorPreco);
    }

    private java.util.List<String> escoposDePreco(String html) {
        java.util.List<String> escopos = new java.util.ArrayList<>();
        Matcher aberturas = PRICE_SCOPE.matcher(html);
        while (aberturas.find()) {
            int fim = fimDoElemento(html, aberturas.group(1), aberturas.end());
            if (fim > aberturas.end()) escopos.add(html.substring(aberturas.start(), fim));
        }
        return escopos;
    }

    private int fimDoElemento(String html, String tag, int inicioConteudo) {
        Matcher tags = Pattern.compile("(?is)</?" + tag + "\\b[^>]*>").matcher(html);
        tags.region(inicioConteudo, html.length());
        int profundidade = 1;
        while (tags.find()) {
            String token = tags.group();
            if (token.startsWith("</")) {
                if (--profundidade == 0) return tags.end();
            } else if (!token.endsWith("/>")) {
                profundidade++;
            }
        }
        return html.length();
    }

    private boolean tituloCorrespondePagina(String html, String tituloSerie, String tituloEdicao, String numero) {
        String esperadoSerie = normalizarTitulo(tituloSerie + " " + numero);
        String esperadoEdicao = normalizarTitulo(tituloEdicao + " " + numero);
        Matcher titulos = PAGE_TITLE.matcher(html);
        while (titulos.find()) {
            String tituloPagina = normalizarTitulo(decodificarEntidades(
                    titulos.group(1) != null ? removerTags(titulos.group(1)) : removerTags(titulos.group(2))));
            if ((!esperadoSerie.isEmpty() && tituloPagina.contains(esperadoSerie))
                    || (!esperadoEdicao.isEmpty() && tituloPagina.contains(esperadoEdicao))) {
                return true;
            }
        }
        return false;
    }

    private String removerTags(String html) {
        return html.replaceAll("(?s)<[^>]*>", " ");
    }

    private String decodificarEntidades(String texto) {
        return texto.replace("&nbsp;", " ")
                .replace("&#160;", " ")
                .replace("&#xA0;", " ")
                .replace("&amp;", "&")
                .replace("&#36;", "$")
                .replace("&#x24;", "$");
    }

    private Optional<PrecoLojaDTO> consultarPaginaPublica(Edicao edicao, LinkEdicao link, URI uri) {
        String chave = "pagina|" + edicao.getId() + "|" + uri;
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

    Optional<BigDecimal> extrairPreco(String html, String codigoBarras, String tituloSerie,
            String tituloEdicao, String numero) {
        Matcher blocos = JSON_LD.matcher(html);
        BigDecimal menorPreco = null;
        while (blocos.find()) {
            try {
                JsonNode produto = encontrarProduto(json.readTree(blocos.group(1)), 0,
                        codigoBarras, tituloSerie, tituloEdicao, numero);
                if (produto == null) continue;
                JsonNode ofertas = produto.path("offers");
                if (ofertas.isArray()) {
                    for (JsonNode oferta : ofertas) {
                        menorPreco = menorPreco(menorPreco, precoDaOferta(oferta));
                    }
                } else {
                    menorPreco = menorPreco(menorPreco, precoDaOferta(ofertas));
                }
            } catch (Exception erro) {
                // Metadados invalidos nao podem ser tratados como um preco confirmado.
            }
        }
        return Optional.ofNullable(menorPreco);
    }

    private Optional<BigDecimal> precoDaOferta(JsonNode oferta) {
        String disponibilidade = oferta.path("availability").asText("");
        String moeda = oferta.path("priceCurrency").asText("");
        if (!disponibilidade.endsWith("/InStock") || !"BRL".equalsIgnoreCase(moeda)) return Optional.empty();
        JsonNode valor = oferta.hasNonNull("price") ? oferta.path("price") : oferta.path("lowPrice");
        try {
            BigDecimal preco = new BigDecimal(valor.asText("0"));
            return preco.signum() > 0 ? Optional.of(preco) : Optional.empty();
        } catch (NumberFormatException erro) {
            return Optional.empty();
        }
    }

    private BigDecimal menorPreco(BigDecimal atual, Optional<BigDecimal> candidato) {
        if (candidato.isEmpty()) return atual;
        return atual == null || candidato.get().compareTo(atual) < 0 ? candidato.get() : atual;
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
