package br.com.hqhub.service;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import br.com.hqhub.dto.PrecoLojaDTO;
import br.com.hqhub.entity.Edicao;
import br.com.hqhub.entity.LinkEdicao;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

@ApplicationScoped
public class AmazonCreatorsApiClient {

    private static final Logger LOG = Logger.getLogger(AmazonCreatorsApiClient.class);
    private static final String CONFIG_NOT_SET = "__NAO_CONFIGURADO__";
    private static final URI CREATORS_API = URI.create("https://creatorsapi.amazon/catalog/v1/getItems");
    private static final Map<String, URI> TOKEN_ENDPOINTS = Map.of(
            "3.1", URI.create("https://api.amazon.com/auth/o2/token"),
            "3.2", URI.create("https://api.amazon.co.uk/auth/o2/token"),
            "3.3", URI.create("https://api.amazon.co.jp/auth/o2/token"));
    private static final Pattern ASIN_PATH = Pattern.compile(
            "(?i)/(?:dp|gp/product|exec/obidos/ASIN)/([A-Z0-9]{10})(?:[/?]|$)");
    private static final Duration PRICE_CACHE_TTL = Duration.ofMinutes(30);
    private static final Duration EMPTY_CACHE_TTL = Duration.ofMinutes(5);
    private static final Duration TOKEN_REFRESH_MARGIN = Duration.ofSeconds(60);
    private static final Duration MIN_REQUEST_INTERVAL = Duration.ofSeconds(1);
    private static final String MARKETPLACE = "www.amazon.com.br";
    private static final List<String> RESOURCES = List.of(
            "itemInfo.title",
            "itemInfo.externalIds",
            "offersV2.listings.availability",
            "offersV2.listings.condition",
            "offersV2.listings.dealDetails",
            "offersV2.listings.merchantInfo",
            "offersV2.listings.price",
            "offersV2.listings.type");

    private final ObjectMapper json;
    private final HttpClient http;
    private final String credentialId;
    private final String credentialSecret;
    private final String credentialVersion;
    private final String configuredPartnerTag;
    private final URI tokenEndpoint;
    private final URI creatorsApiEndpoint;
    private final Clock clock;
    private final Duration requestInterval;
    private final ConcurrentHashMap<String, CachedPrice> prices = new ConcurrentHashMap<>();
    private final AtomicBoolean missingConfigurationLogged = new AtomicBoolean();
    private final AtomicBoolean missingPartnerTagLogged = new AtomicBoolean();
    private volatile CachedToken token;
    private long nextRequestNanos;

    @Inject
    public AmazonCreatorsApiClient(
            ObjectMapper json,
            @ConfigProperty(name = "hqhub.amazon.creators.credential-id", defaultValue = CONFIG_NOT_SET) String credentialId,
            @ConfigProperty(name = "hqhub.amazon.creators.credential-secret", defaultValue = CONFIG_NOT_SET) String credentialSecret,
            @ConfigProperty(name = "hqhub.amazon.creators.credential-version", defaultValue = CONFIG_NOT_SET) String credentialVersion,
            @ConfigProperty(name = "hqhub.amazon.creators.partner-tag", defaultValue = CONFIG_NOT_SET) String configuredPartnerTag,
            @ConfigProperty(name = "hqhub.amazon.creators.request-interval-ms", defaultValue = "1000") long requestIntervalMs) {
        this(json, HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(5))
                        .followRedirects(HttpClient.Redirect.NEVER)
                        .build(),
                normalizarConfiguracao(credentialId), normalizarConfiguracao(credentialSecret),
                normalizarConfiguracao(credentialVersion), normalizarConfiguracao(configuredPartnerTag),
                TOKEN_ENDPOINTS.get(normalizarConfiguracao(credentialVersion)),
                CREATORS_API, Clock.systemUTC(),
                Duration.ofMillis(Math.max(1000, requestIntervalMs)));
    }

    AmazonCreatorsApiClient(ObjectMapper json, HttpClient http, String credentialId, String credentialSecret,
            String credentialVersion, String configuredPartnerTag, URI tokenEndpoint, URI creatorsApiEndpoint,
            Clock clock, Duration requestInterval) {
        this.json = json;
        this.http = http;
        this.credentialId = credentialId == null ? "" : credentialId.trim();
        this.credentialSecret = credentialSecret == null ? "" : credentialSecret;
        this.credentialVersion = credentialVersion == null ? "" : credentialVersion.trim();
        this.configuredPartnerTag = configuredPartnerTag == null ? "" : configuredPartnerTag.trim();
        this.tokenEndpoint = tokenEndpoint;
        this.creatorsApiEndpoint = creatorsApiEndpoint;
        this.clock = clock;
        this.requestInterval = requestInterval.compareTo(MIN_REQUEST_INTERVAL) < 0
                ? MIN_REQUEST_INTERVAL : requestInterval;
    }

    private static String normalizarConfiguracao(String value) {
        if (value == null || value.isBlank() || CONFIG_NOT_SET.equals(value.trim())) return "";
        return value.trim();
    }

    public synchronized Optional<PrecoLojaDTO> consultar(Edicao edicao, LinkEdicao link) {
        String asin = extrairAsin(link.getUrl()).orElse(null);
        if (asin == null) return Optional.empty();
        String partnerTag = tagValida(configuredPartnerTag)
                ? configuredPartnerTag : extrairPartnerTag(link.getUrl()).orElse("");
        if (credentialId.isBlank() || credentialSecret.isBlank() || tokenEndpoint == null) {
            if (missingConfigurationLogged.compareAndSet(false, true)) {
                LOG.warn("Consulta Amazon desativada: configure HQHUB_AMAZON_CREATORS_CREDENTIAL_ID, "
                        + "HQHUB_AMAZON_CREATORS_CREDENTIAL_SECRET e HQHUB_AMAZON_CREATORS_CREDENTIAL_VERSION.");
            }
            return Optional.empty();
        }
        if (!tagValida(partnerTag)) {
            if (missingPartnerTagLogged.compareAndSet(false, true)) {
                LOG.warn("Consulta Amazon desativada: configure HQHUB_AMAZON_CREATORS_PARTNER_TAG "
                        + "ou associe ao link um tracking tag válido.");
            }
            return Optional.empty();
        }

        String cacheKey = edicao.getId() + "|" + link.getId() + "|" + asin + "|" + partnerTag
                + "|" + edicao.getCodigoBarras() + "|" + edicao.getPrecoCapa();
        Instant now = clock.instant();
        CachedPrice cached = prices.get(cacheKey);
        if (cached != null && cached.expiresAt().isAfter(now)) return cached.price();

        Optional<PrecoLojaDTO> price = buscarPreco(edicao, link, asin, partnerTag);
        if (price.isPresent() || !credentialId.isBlank()) {
            Duration ttl = price.isPresent() ? PRICE_CACHE_TTL : EMPTY_CACHE_TTL;
            prices.put(cacheKey, new CachedPrice(price, clock.instant().plus(ttl)));
            if (prices.size() > 2000) prices.clear();
        }
        return price;
    }

    static Optional<String> extrairAsin(String productUrl) {
        try {
            URI uri = URI.create(productUrl);
            String host = uri.getHost();
            if (!"https".equalsIgnoreCase(uri.getScheme()) || host == null
                    || !(host.equalsIgnoreCase("amazon.com.br") || host.equalsIgnoreCase("www.amazon.com.br"))
                    || uri.getUserInfo() != null || (uri.getPort() != -1 && uri.getPort() != 443)) {
                return Optional.empty();
            }
            Matcher matcher = ASIN_PATH.matcher(uri.getPath());
            return matcher.find() ? Optional.of(matcher.group(1).toUpperCase(Locale.ROOT)) : Optional.empty();
        } catch (IllegalArgumentException erro) {
            return Optional.empty();
        }
    }

    private Optional<PrecoLojaDTO> buscarPreco(Edicao edicao, LinkEdicao link, String asin, String partnerTag) {
        try {
            JsonNode item = consultarItem(asin, partnerTag);
            if (item == null || !asin.equalsIgnoreCase(item.path("asin").asText())
                    || !correspondeAEdicao(item, edicao)) {
                return Optional.empty();
            }
            return melhorOferta(item, edicao, link);
        } catch (InterruptedException erro) {
            Thread.currentThread().interrupt();
            LOG.warn("Consulta da Amazon interrompida.");
            return Optional.empty();
        } catch (IOException erro) {
            LOG.warnf("Falha de comunicação com a Amazon Creators API: %s", erro.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    private JsonNode consultarItem(String asin, String partnerTag) throws IOException, InterruptedException {
        String accessToken = obterToken();
        if (accessToken == null) return null;

        Map<String, Object> payload = Map.of(
                "itemIds", List.of(asin),
                "itemIdType", "ASIN",
                "marketplace", MARKETPLACE,
                "partnerTag", partnerTag,
                "condition", "New",
                "currencyOfPreference", "BRL",
                "resources", RESOURCES);
        HttpRequest request = HttpRequest.newBuilder(creatorsApiEndpoint)
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + accessToken)
                .header("Content-Type", "application/json")
                .header("x-marketplace", MARKETPLACE)
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload)))
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200) {
            LOG.warnf("Amazon Creators API GetItems respondeu com HTTP %d.", response.statusCode());
            return null;
        }
        JsonNode items = json.readTree(response.body()).path("itemsResult").path("items");
        if (!items.isArray()) {
            LOG.warn("Amazon Creators API GetItems retornou uma resposta sem itemsResult.items.");
            return null;
        }
        for (JsonNode item : items) {
            if (asin.equalsIgnoreCase(item.path("asin").asText())) return item;
        }
        return null;
    }

    private String obterToken() throws IOException, InterruptedException {
        CachedToken cached = token;
        Instant now = clock.instant();
        if (cached != null && cached.expiresAt().minus(TOKEN_REFRESH_MARGIN).isAfter(now)) {
            return cached.value();
        }

        synchronized (this) {
            cached = token;
            now = clock.instant();
            if (cached != null && cached.expiresAt().minus(TOKEN_REFRESH_MARGIN).isAfter(now)) {
                return cached.value();
            }
            Map<String, String> payload = Map.of(
                    "grant_type", "client_credentials",
                    "client_id", credentialId,
                    "client_secret", credentialSecret,
                    "scope", "creatorsapi::default");
            HttpRequest request = HttpRequest.newBuilder(tokenEndpoint)
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload)))
                    .build();
            HttpResponse<String> response = enviar(request);
            if (response.statusCode() != 200) {
                LOG.warnf("Amazon Login with Amazon respondeu com HTTP %d.", response.statusCode());
                return null;
            }
            JsonNode body = json.readTree(response.body());
            String accessToken = body.path("access_token").asText("");
            long expiresIn = body.path("expires_in").asLong(0);
            if (accessToken.isBlank() || expiresIn <= 0) {
                LOG.warn("Amazon Login with Amazon retornou um token inválido ou sem validade.");
                return null;
            }
            token = new CachedToken(accessToken, clock.instant().plusSeconds(expiresIn));
            return accessToken;
        }
    }

    private HttpResponse<String> enviar(HttpRequest request) throws IOException, InterruptedException {
        aguardarIntervalo();
        return http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private synchronized void aguardarIntervalo() throws InterruptedException {
        long espera = nextRequestNanos - System.nanoTime();
        if (espera > 0) TimeUnit.NANOSECONDS.sleep(espera);
        nextRequestNanos = System.nanoTime() + requestInterval.toNanos();
    }

    private boolean correspondeAEdicao(JsonNode item, Edicao edicao) {
        String codigoBarras = edicao.getCodigoBarras();
        if (codigoBarras != null && !codigoBarras.isBlank()) {
            String codigo = normalizarIdentificador(codigoBarras);
            JsonNode ids = item.path("itemInfo").path("externalIds");
            for (String field : List.of("eans", "isbns", "upcs")) {
                JsonNode values = ids.path(field).path("displayValues");
                if (!values.isArray()) continue;
                for (JsonNode value : values) {
                    if (identificadoresEquivalentes(codigo, normalizarIdentificador(value.asText()))) return true;
                }
            }
            return false;
        }

        String tituloAmazon = normalizarTitulo(item.path("itemInfo").path("title").path("displayValue").asText());
        String tituloSerie = edicao.getSerie() == null ? "" : edicao.getSerie().getTitulo();
        String numero = edicao.getNumero();
        return tituloAmazon.equals(normalizarTitulo(tituloSerie + " " + numero))
                || tituloAmazon.equals(normalizarTitulo(edicao.getTitulo() + " " + numero));
    }

    private Optional<PrecoLojaDTO> melhorOferta(JsonNode item, Edicao edicao, LinkEdicao link) {
        JsonNode listings = item.path("offersV2").path("listings");
        if (!listings.isArray()) return Optional.empty();

        List<Oferta> validas = new ArrayList<>();
        for (JsonNode listing : listings) {
            String condition = listing.path("condition").path("value").asText("");
            String availability = listing.path("availability").path("type").asText("");
            if (!"New".equalsIgnoreCase(condition)
                    || !List.of("IN_STOCK", "IN_STOCK_SCARCE", "LEADTIME", "PREORDER").contains(availability)) {
                continue;
            }
            JsonNode money = listing.path("price").path("money");
            if (!"BRL".equalsIgnoreCase(money.path("currency").asText())) continue;
            BigDecimal amount = decimal(money.path("amount"));
            if (amount == null || amount.signum() <= 0) continue;

            String seller = listing.path("merchantInfo").path("name").asText("");
            String type = listing.path("type").asText("");
            String dealAccess = listing.path("dealDetails").path("accessType").asText("");
            validas.add(new Oferta(amount, availability, seller, type, dealAccess));
        }
        return validas.stream()
                .min((a, b) -> a.preco().compareTo(b.preco()))
                .map(oferta -> new PrecoLojaDTO(link.getId(), "Amazon", link.getUrl(), oferta.preco(),
                        clock.instant(), percentualEconomia(edicao.getPrecoCapa(), oferta.preco()),
                        oferta.disponibilidade(), oferta.vendedor(), oferta.tipo(), oferta.acessoRestrito()));
    }

    private BigDecimal percentualEconomia(BigDecimal precoCapa, BigDecimal precoAtual) {
        if (precoCapa == null || precoAtual == null || precoCapa.signum() <= 0
                || precoAtual.signum() <= 0 || precoAtual.compareTo(precoCapa) >= 0) {
            return null;
        }
        return precoCapa.subtract(precoAtual)
                .multiply(BigDecimal.valueOf(100))
                .divide(precoCapa, 1, RoundingMode.HALF_UP);
    }

    private BigDecimal decimal(JsonNode value) {
        try {
            if (value.isNumber()) return value.decimalValue();
            if (value.isTextual()) return new BigDecimal(value.asText());
            return null;
        } catch (NumberFormatException erro) {
            return null;
        }
    }

    private Optional<String> extrairPartnerTag(String productUrl) {
        try {
            URI uri = URI.create(productUrl);
            String query = uri.getRawQuery();
            if (query == null) return Optional.empty();
            for (String param : query.split("&")) {
                String[] partes = param.split("=", 2);
                if (partes.length == 2 && "tag".equalsIgnoreCase(partes[0])) {
                    return Optional.of(URLDecoder.decode(partes[1], StandardCharsets.UTF_8));
                }
            }
        } catch (IllegalArgumentException erro) {
            return Optional.empty();
        }
        return Optional.empty();
    }

    private boolean tagValida(String partnerTag) {
        return partnerTag != null && partnerTag.matches("[A-Za-z0-9_-]{1,64}");
    }

    private String normalizarIdentificador(String value) {
        return value == null ? "" : value.toUpperCase(Locale.ROOT).replaceAll("[^0-9X]", "");
    }

    private boolean identificadoresEquivalentes(String first, String second) {
        return !first.isEmpty() && (first.equals(second)
                || isbn10Para13(first).filter(second::equals).isPresent()
                || isbn10Para13(second).filter(first::equals).isPresent());
    }

    private Optional<String> isbn10Para13(String isbn) {
        if (isbn.length() != 10) return Optional.empty();
        String noveDigitos = isbn.substring(0, 9);
        if (!noveDigitos.matches("\\d{9}")) return Optional.empty();
        int somaIsbn10 = 0;
        for (int i = 0; i < noveDigitos.length(); i++) {
            somaIsbn10 += Character.digit(noveDigitos.charAt(i), 10) * (10 - i);
        }
        int digitoIsbn10 = (11 - somaIsbn10 % 11) % 11;
        char verificadorEsperado = digitoIsbn10 == 10 ? 'X' : (char) ('0' + digitoIsbn10);
        if (isbn.charAt(9) != verificadorEsperado) return Optional.empty();
        String base = "978" + noveDigitos;
        int soma = 0;
        for (int i = 0; i < base.length(); i++) {
            soma += Character.digit(base.charAt(i), 10) * (i % 2 == 0 ? 1 : 3);
        }
        return Optional.of(base + ((10 - soma % 10) % 10));
    }

    private String normalizarTitulo(String titulo) {
        if (titulo == null) return "";
        return java.text.Normalizer.normalize(titulo, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\b(vol|volume|n|numero)\\b", " ")
                .replaceAll("[^a-z0-9]+", " ")
                .trim()
                .replaceAll("\\s+", " ");
    }

    private record Oferta(
            BigDecimal preco,
            String disponibilidade,
            String vendedor,
            String tipo,
            String acessoRestrito) {
    }

    private record CachedPrice(Optional<PrecoLojaDTO> price, Instant expiresAt) {
    }

    private record CachedToken(String value, Instant expiresAt) {
    }
}
