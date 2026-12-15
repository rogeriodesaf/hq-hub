package br.com.hqhub.service;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class OmnibusNinjaService {
    private static final Pattern REFERENCIA = Pattern.compile("https://www\\.omnibus\\.ninja/editions/[a-z0-9-]+/");
    private static final String BASE = "https://www.omnibus.ninja";
    private static final Pattern RESULTADO = Pattern.compile("href=\"(/editions/[a-z0-9-]+/)\"");
    private static final Pattern JSON_LD = Pattern.compile("(?is)<script[^>]*type=\"application/ld\\+json\"[^>]*>(.*?)</script>");
    private static final Pattern TABELA = Pattern.compile("(?is)<table\\b[^>]*>.*?</table>");
    private static final Pattern LINHA = Pattern.compile("(?is)<tr\\b[^>]*>(.*?)</tr>");
    private static final Pattern CELULA = Pattern.compile("(?is)<td\\b[^>]*>(.*?)</td>");
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/uuuu");
    private static final Map<String, String> LOJAS = Map.of(
            "Amazon BR", "amazon.com.br", "Panini", "panini.com.br",
            "Magazine Luiza", "magazineluiza.com.br", "Mercado Livre", "mercadolivre.com.br",
            "Shopee", "shopee.com.br");

    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(4)).followRedirects(HttpClient.Redirect.NEVER).build();
    private final Map<String, Cache> cache = new ConcurrentHashMap<>();

    public OmnibusNinjaService(ObjectMapper json) {
        this.json = json;
    }

    public List<Oferta> consultar(String url, String codigoBarras, String tituloSerie) {
        String isbn = codigoBarras == null ? "" : codigoBarras.replaceAll("[^0-9]", "");
        if (!isbn.matches("97[89][0-9]{10}")) return List.of();
        String termo = tituloSerie == null ? "" : tituloSerie.trim();
        if (!referenciaValida(url) && termo.isEmpty()) return List.of();

        if (cache.size() >= 512) cache.clear();
        return cache.compute(url + "|" + isbn, (chave, anterior) -> {
            Instant agora = Instant.now();
            if (anterior != null && anterior.expira().isAfter(agora)) return anterior;
            List<Oferta> ofertas = buscar(url, isbn, termo);
            return new Cache(ofertas, agora.plus(Duration.ofMinutes(ofertas.isEmpty() ? 10 : 30)));
        }).ofertas();
    }

    public boolean referenciaValida(String url) {
        return url != null && REFERENCIA.matcher(url).matches();
    }

    private List<Oferta> buscar(String url, String isbn, String termo) {
        try {
            if (referenciaValida(url)) return extrair(pagina(url), isbn, url);
            String consulta = URLEncoder.encode(termo.substring(0, Math.min(termo.length(), 120)), StandardCharsets.UTF_8);
            String resultados = pagina(BASE + "/editions/?q=" + consulta);
            List<String> candidatos = RESULTADO.matcher(resultados).results().map(m -> BASE + m.group(1))
                    .distinct().limit(3).toList();
            for (String candidato : candidatos) {
                List<Oferta> ofertas = extrair(pagina(candidato), isbn, candidato);
                if (!ofertas.isEmpty()) return ofertas;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException e) {
            // O comparador direto do catálogo continua disponível quando a fonte falha.
        }
        return List.of();
    }

    private String pagina(String url) throws IOException, InterruptedException {
        var pedido = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(4))
                .header("Accept", "text/html").header("User-Agent", "ColecionaHQ/1.0 (https://hqhub.space)")
                .GET().build();
        var resposta = http.send(pedido, HttpResponse.BodyHandlers.ofString());
        return resposta.statusCode() == 200 && resposta.body().length() <= 1_000_000 ? resposta.body() : "";
    }

    List<Oferta> extrair(String pagina, String isbn, String urlFonte) {
        var scripts = JSON_LD.matcher(pagina);
        while (scripts.find()) {
            JsonNode produto;
            try {
                produto = json.readTree(scripts.group(1));
            } catch (IOException e) {
                continue;
            }
            if (produto == null || !"Product".equals(produto.path("@type").asText())
                    || !isbn.equals(produto.path("isbn").asText())) continue;

            var ofertas = new ArrayList<Oferta>();
            for (JsonNode item : produto.path("offers").path("offers")) {
                String loja = item.path("seller").path("name").asText();
                String url = item.path("url").asText();
                if (!"BRL".equals(item.path("priceCurrency").asText()) || !lojaValida(loja, url)) continue;
                BigDecimal preco;
                try {
                    preco = new BigDecimal(item.path("price").asText());
                } catch (NumberFormatException e) {
                    continue;
                }
                if (preco.signum() <= 0) continue;
                String estoque = switch (item.path("availability").asText()) {
                    case "https://schema.org/InStock" -> "IN_STOCK";
                    case "https://schema.org/OutOfStock", "https://schema.org/SoldOut" -> "OUT_OF_STOCK";
                    case "https://schema.org/PreOrder" -> "PREORDER";
                    default -> null;
                };
                ofertas.add(new Oferta(loja, url, preco, estoque, dataDaOferta(pagina, loja, preco), urlFonte));
            }
            return List.copyOf(ofertas);
        }
        return List.of();
    }

    private boolean lojaValida(String loja, String url) {
        String dominio = LOJAS.get(loja);
        if (dominio == null) return false;
        try {
            URI uri = URI.create(url);
            String host = uri.getHost();
            return "https".equals(uri.getScheme()) && uri.getUserInfo() == null && uri.getPort() == -1
                    && host != null && (host.equals(dominio) || host.endsWith("." + dominio));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private LocalDate dataDaOferta(String pagina, String loja, BigDecimal preco) {
        var tabelas = TABELA.matcher(pagina);
        String valor = preco.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString().replace('.', ',');
        while (tabelas.find()) {
            if (!tabelas.group().contains("Atualizado em")) continue;
            var linhas = LINHA.matcher(tabelas.group());
            while (linhas.find()) {
                var celulas = CELULA.matcher(linhas.group(1)).results()
                        .map(celula -> celula.group(1).replaceAll("<[^>]+>", " ").replaceAll("\\s+", " ").trim())
                        .toList();
                if (celulas.size() != 7 || !celulas.get(0).replace("Melhor preço", "").trim().equals(loja)
                        || !celulas.get(2).replace(".", "").contains(valor)) continue;
                try {
                    return LocalDate.parse(celulas.get(5), DATA);
                } catch (DateTimeParseException e) {
                    return null;
                }
            }
        }
        return null;
    }

    public record Oferta(String loja, String url, BigDecimal preco, String disponibilidade,
            LocalDate atualizadoEm, String urlFonte) {}

    private record Cache(List<Oferta> ofertas, Instant expira) {}
}
