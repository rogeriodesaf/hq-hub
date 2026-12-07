package br.com.hqhub.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import br.com.hqhub.dto.PrecoLojaDTO;
import br.com.hqhub.entity.Edicao;
import br.com.hqhub.entity.LinkEdicao;
import br.com.hqhub.entity.Serie;
import br.com.hqhub.entity.TipoLinkEdicao;

class AmazonCreatorsApiClientTest {

    private static final String ASIN = "B0TEST0001";
    private static final String EAN = "9780000000002";
    private final ObjectMapper json = new ObjectMapper();
    private final AtomicInteger tokenRequests = new AtomicInteger();
    private final AtomicInteger itemRequests = new AtomicInteger();
    private final AtomicReference<String> tokenPayload = new AtomicReference<>();
    private final AtomicReference<String> itemPayload = new AtomicReference<>();
    private final AtomicReference<String> authorizationHeader = new AtomicReference<>();
    private final AtomicReference<String> marketplaceHeader = new AtomicReference<>();
    private HttpServer server;
    private URI baseUri;
    private boolean matchingEdition = true;
    private boolean availableOffers = true;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/auth", this::token);
        server.createContext("/catalog/v1/getItems", this::getItems);
        server.start();
        baseUri = URI.create("http://127.0.0.1:" + server.getAddress().getPort());
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void consultaAsinConfereEdicaoEscolheMenorOfertaEReutilizaTokenECotacao() {
        AmazonCreatorsApiClient client = client();
        Edicao edicao = edicao(1L, EAN);
        LinkEdicao link = link(10L, "https://www.amazon.com.br/dp/" + ASIN + "?tag=loja-20");

        PrecoLojaDTO first = client.consultar(edicao, link).orElseThrow();
        PrecoLojaDTO cached = client.consultar(edicao, link).orElseThrow();

        assertEquals(1, tokenRequests.get());
        assertEquals(1, itemRequests.get());
        assertTrue(tokenPayload.get().contains("\"client_id\":\"credential-id\""));
        assertTrue(tokenPayload.get().contains("\"client_secret\":\"credential-secret\""));
        assertTrue(itemPayload.get().contains("\"itemIds\":[\"" + ASIN + "\"]"));
        assertTrue(itemPayload.get().contains("\"partnerTag\":\"default-20\""));
        assertTrue(itemPayload.get().contains("\"currencyOfPreference\":\"BRL\""));
        assertTrue(itemPayload.get().contains("\"offersV2.listings.price\""));
        assertTrue(itemPayload.get().contains("\"itemInfo.externalIds\""));
        assertTrue(authorizationHeader.get().startsWith("Bearer "));
        assertEquals("www.amazon.com.br", marketplaceHeader.get());
        assertEquals(new BigDecimal("32.68"), first.preco());
        assertEquals("Amazon", first.loja());
        assertEquals("Amazon Brasil", first.vendedor());
        assertEquals("IN_STOCK", first.disponibilidade());
        assertEquals(new BigDecimal("28.8"), first.percentualEconomia());
        assertEquals(Instant.parse("2026-12-06T12:00:00Z"), first.consultadoEm());
        assertEquals(first, cached);
    }

    @Test
    void naoRetornaPrecoQuandoIdentificadoresNaoCorrespondemAEdicao() {
        matchingEdition = false;

        assertTrue(client().consultar(edicao(2L, EAN),
                link(20L, "https://www.amazon.com.br/dp/" + ASIN)).isEmpty());
        assertEquals(1, itemRequests.get());
    }

    @Test
    void validaDigitoVerificadorAntesDeCompararIsbn10ComEan13() {
        AmazonCreatorsApiClient client = client();

        assertTrue(client.consultar(edicao(4L, "0000000000"),
                link(40L, "https://www.amazon.com.br/dp/" + ASIN)).isPresent());
        assertTrue(client.consultar(edicao(5L, "0000000001"),
                link(50L, "https://www.amazon.com.br/dp/" + ASIN)).isEmpty());
        assertEquals(2, itemRequests.get());
    }

    @Test
    void naoRetornaOfertaSemDisponibilidade() {
        availableOffers = false;

        assertTrue(client().consultar(edicao(3L, EAN),
                link(30L, "https://www.amazon.com.br/dp/" + ASIN)).isEmpty());
    }

    @Test
    void credenciaisAusentesDesativamApiSemFalhar() {
        AmazonCreatorsApiClient client = new AmazonCreatorsApiClient(
                json,
                HttpClient.newHttpClient(),
                "__NAO_CONFIGURADO__",
                "__NAO_CONFIGURADO__",
                "__NAO_CONFIGURADO__",
                "__NAO_CONFIGURADO__",
                null,
                baseUri.resolve("/catalog/v1/getItems"),
                Clock.fixed(Instant.parse("2026-12-06T12:00:00Z"), ZoneOffset.UTC),
                Duration.ofSeconds(1));

        assertTrue(client.consultar(edicao(6L, EAN),
                link(60L, "https://www.amazon.com.br/dp/" + ASIN)).isEmpty());
        assertEquals(0, tokenRequests.get());
        assertEquals(0, itemRequests.get());
    }

    @Test
    void extraiAsinSomenteDeLinkDeProdutoDoMarketplaceBrasileiro() {
        assertEquals(ASIN, AmazonCreatorsApiClient.extrairAsin(
                "https://www.amazon.com.br/gp/product/" + ASIN).orElseThrow());
        assertFalse(AmazonCreatorsApiClient.extrairAsin(
                "https://www.amazon.com.br/s?k=" + ASIN).isPresent());
        assertFalse(AmazonCreatorsApiClient.extrairAsin(
                "https://example.com/dp/" + ASIN).isPresent());
    }

    private AmazonCreatorsApiClient client() {
        return new AmazonCreatorsApiClient(
                json,
                HttpClient.newHttpClient(),
                "credential-id",
                "credential-secret",
                "3.1",
                "default-20",
                baseUri.resolve("/auth"),
                baseUri.resolve("/catalog/v1/getItems"),
                Clock.fixed(Instant.parse("2026-12-06T12:00:00Z"), ZoneOffset.UTC),
                Duration.ofSeconds(1));
    }

    private Edicao edicao(Long id, String codigoBarras) {
        Serie serie = new Serie();
        serie.setTitulo("Absolute Batman");
        Edicao edicao = new Edicao();
        edicao.setId(id);
        edicao.setNumero("1");
        edicao.setCodigoBarras(codigoBarras);
        edicao.setPrecoCapa(new BigDecimal("45.90"));
        edicao.setSerie(serie);
        return edicao;
    }

    private LinkEdicao link(Long id, String url) {
        LinkEdicao link = new LinkEdicao();
        link.setId(id);
        link.setTipo(TipoLinkEdicao.AMAZON);
        link.setUrl(url);
        return link;
    }

    private void token(HttpExchange exchange) throws IOException {
        tokenRequests.incrementAndGet();
        tokenPayload.set(new String(exchange.getRequestBody().readAllBytes()));
        responder(exchange, 200, "{\"access_token\":\"test-access-token\",\"expires_in\":3600}");
    }

    private void getItems(HttpExchange exchange) throws IOException {
        itemRequests.incrementAndGet();
        itemPayload.set(new String(exchange.getRequestBody().readAllBytes()));
        authorizationHeader.set(exchange.getRequestHeaders().getFirst("Authorization"));
        marketplaceHeader.set(exchange.getRequestHeaders().getFirst("x-marketplace"));
        String externalIds = matchingEdition
                ? "{\"eans\":{\"displayValues\":[\"" + EAN + "\"]}}"
                : "{\"eans\":{\"displayValues\":[\"9780000000019\"]}}";
        String listings = availableOffers
                ? """
                  "offersV2":{"listings":[
                    {"condition":{"value":"New"},"availability":{"type":"IN_STOCK"},
                     "merchantInfo":{"name":"Amazon Brasil"},"price":{"money":{"amount":32.68,"currency":"BRL"}}},
                    {"condition":{"value":"New"},"availability":{"type":"IN_STOCK"},
                     "merchantInfo":{"name":"Outro vendedor"},"price":{"money":{"amount":34.40,"currency":"BRL"}}},
                    {"condition":{"value":"Used"},"availability":{"type":"IN_STOCK"},
                     "merchantInfo":{"name":"Usado"},"price":{"money":{"amount":10.00,"currency":"BRL"}}}
                  ]}
                  """
                : "\"offersV2\":{\"listings\":[{\"condition\":{\"value\":\"New\"},"
                        + "\"availability\":{\"type\":\"OUT_OF_STOCK\"},"
                        + "\"price\":{\"money\":{\"amount\":32.68,\"currency\":\"BRL\"}}}]}";
        String response = """
                {"itemsResult":{"items":[{"asin":"%s",
                  "itemInfo":{"title":{"displayValue":"Absolute Batman Volume 1"},
                    "externalIds":%s},
                  %s
                }]}}
                """.formatted(ASIN, externalIds, listings);
        responder(exchange, 200, response);
    }

    private void responder(HttpExchange exchange, int status, String body) throws IOException {
        byte[] response = body.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, response.length);
        try (var output = exchange.getResponseBody()) {
            output.write(response);
        }
    }
}
