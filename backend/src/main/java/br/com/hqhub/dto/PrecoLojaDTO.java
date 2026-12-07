package br.com.hqhub.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record PrecoLojaDTO(
        Long linkId,
        String loja,
        String url,
        BigDecimal preco,
        Instant consultadoEm,
        BigDecimal percentualEconomia,
        String disponibilidade,
        String vendedor,
        String tipoOferta,
        String acessoRestrito) {

    public PrecoLojaDTO(Long linkId, String loja, String url, BigDecimal preco, Instant consultadoEm) {
        this(linkId, loja, url, preco, consultadoEm, null, null, null, null, null);
    }
}
