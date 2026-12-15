package br.com.hqhub.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;

class OmnibusNinjaServiceTest {
    private final OmnibusNinjaService service = new OmnibusNinjaService(new ObjectMapper());

    @Test
    void exigeIsbnIdenticoEEvitaAssociarOfertasDeOutraLojaOuEdicao() {
        String html = """
                <script type="application/ld+json">
                {"@type":"Product","isbn":"9786525923468","offers":{"offers":[
                  {"price":"269.90","priceCurrency":"BRL","availability":"https://schema.org/InStock",
                   "seller":{"name":"Amazon BR"},"url":"https://www.amazon.com.br/dp/6525923468"},
                  {"price":"359.90","priceCurrency":"BRL","availability":"https://schema.org/OutOfStock",
                   "seller":{"name":"Panini"},"url":"https://panini.com.br/atos-de-vinganca-omnibus"},
                  {"price":"0.01","priceCurrency":"BRL","seller":{"name":"Panini"},"url":"https://panini.com.br.example.com/produto"}
                ]}}
                </script>
                <table><thead><tr><th>Atualizado em</th></tr></thead><tbody>
                  <tr><td>Amazon BR <span>Melhor preço</span></td><td>BR</td><td>R$ 289,90 R$ 269,90</td>
                      <td>0,36</td><td>Em estoque</td><td>13/12/2026</td><td>Link</td></tr>
                  <tr><td>Panini</td><td>BR</td><td>R$ 359,90</td>
                      <td>0,48</td><td>Esgotado</td><td>15/12/2026</td><td>Link</td></tr>
                </tbody></table>
                """;
        String fonte = "https://www.omnibus.ninja/editions/atos-de-vinganca-omnibus/";
        assertTrue(service.extrair(html, "9786525916989", fonte).isEmpty());
        var ofertas = service.extrair(html, "9786525923468", fonte);
        assertEquals(2, ofertas.size());
        assertEquals(new BigDecimal("269.90"), ofertas.getFirst().preco());
        assertEquals(LocalDate.of(2026, 12, 13), ofertas.getFirst().atualizadoEm());
        assertEquals("OUT_OF_STOCK", ofertas.getLast().disponibilidade());
        assertEquals(fonte, ofertas.getLast().urlFonte());
    }
}
