package br.com.hqhub.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record PrecoLojaDTO(Long linkId, String loja, String url, BigDecimal preco, Instant consultadoEm) {
}
