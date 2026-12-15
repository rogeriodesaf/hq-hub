package br.com.hqhub.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import br.com.hqhub.entity.Edicao;
import br.com.hqhub.entity.Editora;
import br.com.hqhub.entity.PublicacaoRelacionada;
import br.com.hqhub.entity.Serie;
import br.com.hqhub.entity.TipoPublicacaoRelacionada;
import br.com.hqhub.entity.TipoSerie;
import br.com.hqhub.mapper.EdicaoMapper;
import br.com.hqhub.mapper.PublicacaoRelacionadaMapper;
import br.com.hqhub.repository.EdicaoRepository;
import br.com.hqhub.repository.PublicacaoHistoriaRepository;
import br.com.hqhub.repository.PublicacaoRelacionadaRepository;

class PublicacaoRelacionadaServiceTest {
    private static final String FILTRO_EDICAO = "edicaoOrigem.id = ?1 or edicaoDestino.id = ?1";

    private final PublicacaoRelacionadaRepository relacionadas = mock(PublicacaoRelacionadaRepository.class);
    private final EdicaoRepository edicoes = mock(EdicaoRepository.class);
    private final PublicacaoHistoriaRepository historias = mock(PublicacaoHistoriaRepository.class);
    private final PublicacaoRelacionadaService service = new PublicacaoRelacionadaService(
            relacionadas, edicoes, historias, new PublicacaoRelacionadaMapper(new EdicaoMapper()));

    @Test
    void exibeRepublicacaoAutomaticaEReaproveitaVinculoManualNoSentidoInverso() {
        Edicao atual = edicao(18L, TipoSerie.BRASILEIRA);
        Edicao vinculada = edicao(2L, TipoSerie.BRASILEIRA);
        Edicao descoberta = edicao(3L, TipoSerie.BRASILEIRA);
        PublicacaoRelacionada manual = new PublicacaoRelacionada();
        manual.setId(99L);
        manual.setEdicaoOrigem(vinculada);
        manual.setEdicaoDestino(atual);
        manual.setTipo(TipoPublicacaoRelacionada.REPUBLICADA_EM);
        when(edicoes.findByIdOptional(18L)).thenReturn(Optional.of(atual));
        when(relacionadas.list(FILTRO_EDICAO, 18L)).thenReturn(List.of(manual));
        when(historias.listarEdicoesBrasileirasComHistoriasEmComum(18L)).thenReturn(List.of(vinculada, descoberta));

        var resultado = service.listarPorEdicao(18L);

        assertEquals(2, resultado.size());
        assertEquals(99L, resultado.getFirst().id());
        assertNull(resultado.getLast().id());
        assertEquals(TipoPublicacaoRelacionada.REPUBLICADA_EM, resultado.getLast().tipo());
        assertEquals(18L, resultado.getLast().edicaoOrigem().id());
        assertEquals(3L, resultado.getLast().edicaoDestino().id());
    }

    @Test
    void mantemAConsultaDeOriginaisEstrangeirasSemInferirRepublicacaoBrasileira() {
        when(edicoes.findByIdOptional(1L)).thenReturn(Optional.of(edicao(1L, TipoSerie.ESTRANGEIRA)));
        when(relacionadas.list(FILTRO_EDICAO, 1L)).thenReturn(List.of());

        assertEquals(List.of(), service.listarPorEdicao(1L));
        verifyNoInteractions(historias);
    }

    private Edicao edicao(Long id, TipoSerie tipo) {
        Editora editora = new Editora();
        editora.setId(1L);
        editora.setNome("Editora");
        Serie serie = new Serie();
        serie.setId(id);
        serie.setTitulo("Série " + id);
        serie.setEditora(editora);
        serie.setTipoSerie(tipo);
        Edicao edicao = new Edicao();
        edicao.setId(id);
        edicao.setNumero(id.toString());
        edicao.setSerie(serie);
        return edicao;
    }
}
