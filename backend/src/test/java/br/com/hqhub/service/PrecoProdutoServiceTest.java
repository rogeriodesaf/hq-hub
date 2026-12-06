package br.com.hqhub.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;

class PrecoProdutoServiceTest {

    private final PrecoProdutoService service = new PrecoProdutoService(new ObjectMapper());

    @Test
    void extraiPrecoSomenteQuandoIsbnEEstoqueConferem() {
        String html = pagina("Absolute Batman Volume 01", "9786525940205", "InStock", "17.91");
        assertEquals(new BigDecimal("17.91"), service.extrairPreco(html,
                "978-6525940205", "Absolute Batman", null, "1").orElseThrow());
        assertTrue(service.extrairPreco(html, "9786525953434", "Absolute Batman", null, "1").isEmpty());
        assertTrue(service.extrairPreco(pagina("Absolute Batman Volume 01", "9786525940205", "OutOfStock", "17.91"),
                "9786525940205", "Absolute Batman", null, "1").isEmpty());
    }

    @Test
    void semIsbnExigeTituloENumeroExatos() {
        String html = pagina("Absolute Batman Volume 01", "9786525940205", "InStock", "17.91");
        assertEquals(new BigDecimal("17.91"), service.extrairPreco(html,
                null, "Absolute Batman", null, "1").orElseThrow());
        assertTrue(service.extrairPreco(html, null, "Absolute Batman", null, "2").isEmpty());
    }

    @Test
    void ignoraOutroProdutoNoMesmoBlocoDeMetadados() {
        String html = "<script type=\"application/ld+json\">{\"@graph\":["
                + "{\"@type\":\"Product\",\"name\":\"Outra edição\",\"sku\":\"9999999999999\","
                + "\"offers\":{\"price\":\"4.99\",\"priceCurrency\":\"BRL\",\"availability\":\"https://schema.org/InStock\"}},"
                + "{\"@type\":\"Product\",\"name\":\"Absolute Batman Volume 01\",\"sku\":\"9786525940205\","
                + "\"offers\":{\"price\":\"17.91\",\"priceCurrency\":\"BRL\",\"availability\":\"https://schema.org/InStock\"}}]}"
                + "</script>";
        assertEquals(new BigDecimal("17.91"), service.extrairPreco(html,
                "9786525940205", "Absolute Batman", null, "1").orElseThrow());
    }

    private String pagina(String titulo, String sku, String estoque, String preco) {
        return "<script type=\"application/ld+json\">{\"@type\":\"ItemPage\",\"mainEntity\":"
                + "{\"@type\":\"Product\",\"name\":\"" + titulo + "\",\"sku\":\"" + sku + "\","
                + "\"offers\":{\"price\":\"" + preco + "\",\"priceCurrency\":\"BRL\","
                + "\"availability\":\"https://schema.org/" + estoque + "\"}}}</script>";
    }
}
