package br.com.hqhub.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;

class PrecoProdutoServiceTest {

    private final PrecoProdutoService service = new PrecoProdutoService(new ObjectMapper());

    @Test
    void confirmaPrecoERegistraQuandoOProdutoEstaEsgotado() {
        String html = pagina("Absolute Batman Volume 01", "9786525940205", "InStock", "17.91");
        assertEquals(new BigDecimal("17.91"), service.extrairOfertaEstruturada(html,
                "978-6525940205", "Absolute Batman", null, "1").orElseThrow().preco());
        assertTrue(service.extrairOfertaEstruturada(html, "9786525953434", "Absolute Batman", null, "1").isEmpty());
        var esgotada = service.extrairOfertaCatalogo(pagina("Absolute Batman Volume 01", "9786525940205", "OutOfStock", "17.91"),
                "9786525940205", "Absolute Batman", null, "1").orElseThrow();
        assertEquals(new PrecoProdutoService.OfertaPagina(new BigDecimal("17.91"), "OUT_OF_STOCK"), esgotada);
    }

    @Test
    void semIsbnExigeTituloENumeroExatos() {
        String html = pagina("Absolute Batman Volume 01", "9786525940205", "InStock", "17.91");
        assertEquals(new BigDecimal("17.91"), service.extrairOfertaEstruturada(html,
                null, "Absolute Batman", null, "1").orElseThrow().preco());
        assertTrue(service.extrairOfertaEstruturada(html, null, "Absolute Batman", null, "2").isEmpty());
    }

    @Test
    void ignoraOutroProdutoNoMesmoBlocoDeMetadados() {
        String html = "<script type=\"application/ld+json\">{\"@graph\":["
                + "{\"@type\":\"Product\",\"name\":\"Outra edição\",\"sku\":\"9999999999999\","
                + "\"offers\":{\"price\":\"4.99\",\"priceCurrency\":\"BRL\",\"availability\":\"https://schema.org/InStock\"}},"
                + "{\"@type\":\"Product\",\"name\":\"Absolute Batman Volume 01\",\"sku\":\"9786525940205\","
                + "\"offers\":{\"price\":\"17.91\",\"priceCurrency\":\"BRL\",\"availability\":\"https://schema.org/InStock\"}}]}"
                + "</script>";
        assertEquals(new BigDecimal("17.91"), service.extrairOfertaEstruturada(html,
                "9786525940205", "Absolute Batman", null, "1").orElseThrow().preco());
    }

    @Test
    void retornaMenorPrecoDeOfertaValidaDoMesmoProduto() {
        String html = "<script type=\"application/ld+json\">{\"@type\":\"Product\","
                + "\"name\":\"Absolute Batman Volume 01\",\"sku\":\"9786525940205\","
                + "\"offers\":["
                + "{\"price\":\"34.40\",\"priceCurrency\":\"BRL\","
                + "\"availability\":\"https://schema.org/InStock\"},"
                + "{\"lowPrice\":\"32.68\",\"priceCurrency\":\"BRL\","
                + "\"availability\":\"https://schema.org/InStock\"},"
                + "{\"price\":\"10.00\",\"priceCurrency\":\"BRL\","
                + "\"availability\":\"https://schema.org/OutOfStock\"}]}</script>";

        assertEquals(new BigDecimal("32.68"), service.extrairOfertaEstruturada(html,
                "9786525940205", "Absolute Batman", null, "1").orElseThrow().preco());
    }

    @Test
    void usaTituloExatoQuandoAPaginaNaoExibeOCodigoDeBarras() {
        String html = pagina("Absolute Batman Volume 01", "B0EXAMPLE1", "InStock", "32.68");

        assertEquals(new BigDecimal("32.68"), service.extrairOfertaCatalogo(html,
                "9786525940205", "Absolute Batman", null, "1").orElseThrow().preco());
        assertTrue(service.extrairOfertaCatalogo(pagina("Absolute Batman Volume 02", "B0EXAMPLE2",
                "InStock", "32.68"), "9786525940205", "Absolute Batman", null, "1").isEmpty());
    }

    @Test
    void leMenorPrecoVisivelNaPaginaDoProdutoEIgnoraPrecoAntigo() {
        String html = """
                <html><head><title>Absolute Batman Volume 01: Edição de Colecionador</title></head>
                <body>
                  <h1 id="productTitle">Absolute Batman Volume 01</h1>
                  <div id="buybox-top-container">
                    <span class="a-price"><span class="a-offscreen">R$ 34,40</span></span>
                    <span class="price">R$ 32,68</span>
                    <span class="price old-price">R$ 45,90</span>
                  </div>
                  <div id="recommendations"><span class="price">R$ 1,00</span></div>
                </body></html>
                """;

        assertEquals(new BigDecimal("32.68"), service.extrairOfertaCatalogo(html,
                "9786525940205", "Absolute Batman", null, "1").orElseThrow().preco());
        assertTrue(service.extrairOfertaCatalogo(html, "9786525940205",
                "Absolute Batman", null, "2").isEmpty());
    }

    @Test
    void lePrecoDeFormatoAmazonEIgnoraRecomendacoesDeOutrosProdutos() {
        String html = """
                <html><head><title>John Constantine, Hellblazer. Condenado Volume 6 | Amazon.com.br</title></head>
                <body>
                  <h1 id="productTitle">John Constantine, Hellblazer. Condenado Volume 6</h1>
                  <div id="buybox-top-container">
                    <div id="tmmSwatches">
                      <div id="tmm-grid-swatch-PAPERBACK">
                        <span class="slot-price">a partir de R$ 286,90</span>
                      </div>
                    </div>
                  </div>
                  <div id="recommendations">
                    <span class="a-price"><span class="a-offscreen">R$ 31,18</span></span>
                  </div>
                </body></html>
                """;

        assertEquals(new BigDecimal("286.90"), service.extrairOfertaCatalogo(html,
                "9786555125906", "John Constantine, Hellblazer - Condenado",
                "John Constantine, Hellblazer - Condenado Vol. 6", "6").orElseThrow().preco());
    }

    private String pagina(String titulo, String sku, String estoque, String preco) {
        return "<script type=\"application/ld+json\">{\"@type\":\"ItemPage\",\"mainEntity\":"
                + "{\"@type\":\"Product\",\"name\":\"" + titulo + "\",\"sku\":\"" + sku + "\","
                + "\"offers\":{\"price\":\"" + preco + "\",\"priceCurrency\":\"BRL\","
                + "\"availability\":\"https://schema.org/" + estoque + "\"}}}</script>";
    }
}
