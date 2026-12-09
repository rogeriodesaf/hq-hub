package br.com.hqhub.service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.text.Normalizer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import br.com.hqhub.dto.CadastroConteudoOriginalPaniniDTO;
import br.com.hqhub.dto.CadastroEdicaoBrasileiraPaniniDTO;
import br.com.hqhub.dto.CadastroEdicaoOriginalPaniniDTO;
import br.com.hqhub.dto.CadastroEdicoesOriginaisPaniniDTO;
import br.com.hqhub.dto.CadastroEdicoesOriginaisPaniniDTO.ReferenciaEdicaoOriginalPaniniDTO;
import br.com.hqhub.dto.EdicaoComicVineRespostaDTO;
import br.com.hqhub.dto.PreviaConteudoOriginalPaniniDTO;
import br.com.hqhub.dto.PreviaConteudoOriginalPaniniDTO.CandidatoEdicaoOriginalPaniniDTO;
import br.com.hqhub.dto.PreviaConteudoOriginalPaniniDTO.ReferenciaConteudoOriginalPaniniDTO;
import br.com.hqhub.dto.ResultadoCadastroConteudoOriginalPaniniDTO;
import br.com.hqhub.dto.ResultadoCadastroEdicaoBrasileiraPaniniDTO;
import br.com.hqhub.dto.ResultadoCadastroEdicoesOriginaisPaniniDTO;
import br.com.hqhub.dto.ResultadoCadastroEdicoesOriginaisPaniniDTO.ResultadoEdicaoOriginalPaniniDTO;
import br.com.hqhub.dto.VolumeComicVineRespostaDTO;
import br.com.hqhub.entity.Edicao;
import br.com.hqhub.entity.Editora;
import br.com.hqhub.entity.PublicacaoRelacionada;
import br.com.hqhub.entity.PostagemFeed;
import br.com.hqhub.entity.Serie;
import br.com.hqhub.entity.TipoPublicacaoRelacionada;
import br.com.hqhub.entity.TipoSerie;
import br.com.hqhub.exception.RecursoNaoEncontradoException;
import br.com.hqhub.exception.RegraNegocioException;
import br.com.hqhub.repository.EdicaoRepository;
import br.com.hqhub.repository.EditoraRepository;
import br.com.hqhub.repository.PublicacaoRelacionadaRepository;
import br.com.hqhub.repository.PostagemFeedRepository;
import br.com.hqhub.repository.SerieRepository;
import br.com.hqhub.mapper.EdicaoMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

@ApplicationScoped
public class ConteudoOriginalPaniniService {

    private static final String FONTE_PANINI = "PANINI";
    private final EdicaoRepository edicaoRepository;
    private final PublicacaoRelacionadaRepository publicacaoRelacionadaRepository;
    private final ConteudoOriginalPaniniParser parser;
    private final IntegracaoExternaService integracaoExternaService;
    private final EditoraRepository editoraRepository;
    private final SerieRepository serieRepository;
    private final ArmazenamentoImagemService armazenamentoImagemService;
    private final EdicaoMapper edicaoMapper;
    private final PostagemFeedRepository postagemFeedRepository;
    private final UsuarioAutenticadoService usuarioAutenticadoService;
    private final HttpClient httpClient;

    public ConteudoOriginalPaniniService(
            EdicaoRepository edicaoRepository,
            PublicacaoRelacionadaRepository publicacaoRelacionadaRepository,
            ConteudoOriginalPaniniParser parser,
            IntegracaoExternaService integracaoExternaService,
            EditoraRepository editoraRepository,
            SerieRepository serieRepository,
            ArmazenamentoImagemService armazenamentoImagemService,
            EdicaoMapper edicaoMapper,
            PostagemFeedRepository postagemFeedRepository,
            UsuarioAutenticadoService usuarioAutenticadoService) {
        this.edicaoRepository = edicaoRepository;
        this.publicacaoRelacionadaRepository = publicacaoRelacionadaRepository;
        this.parser = parser;
        this.integracaoExternaService = integracaoExternaService;
        this.editoraRepository = editoraRepository;
        this.serieRepository = serieRepository;
        this.armazenamentoImagemService = armazenamentoImagemService;
        this.edicaoMapper = edicaoMapper;
        this.postagemFeedRepository = postagemFeedRepository;
        this.usuarioAutenticadoService = usuarioAutenticadoService;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(12))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    @Transactional
    public CandidatoEdicaoOriginalPaniniDTO cadastrarEdicaoOriginal(CadastroEdicaoOriginalPaniniDTO dto) {
        PreviaConteudoOriginalPaniniDTO previa = analisar(dto.urlPanini());
        boolean declaradaPelaPanini = previa.referencias().stream().anyMatch(referencia ->
                normalizar(referencia.serie()).equals(normalizar(dto.serie()))
                        && java.util.Objects.equals(referencia.anoSerie(), dto.anoSerie())
                        && normalizar(referencia.numero()).equals(normalizar(dto.numero())));
        if (!declaradaPelaPanini) {
            throw new RegraNegocioException("A edição solicitada não consta no conteúdo original da página da Panini.");
        }

        ResolucaoComicVine resolucao = resolverEdicaoComicVine(dto);
        EdicaoComicVineRespostaDTO externa = resolucao.edicao();
        Edicao edicao = localizarOuCriarEdicaoComicVine(externa, resolucao.volume(), dto, null);
        return paraCandidato(edicao);
    }

    @Transactional
    public ResultadoCadastroEdicoesOriginaisPaniniDTO cadastrarEdicoesOriginais(
            CadastroEdicoesOriginaisPaniniDTO dto) {
        PreviaConteudoOriginalPaniniDTO previa = analisar(dto.urlPanini());
        validarReferenciasLote(dto.referencias(), previa);

        Map<GrupoSerie, List<ReferenciaEdicaoOriginalPaniniDTO>> grupos = new LinkedHashMap<>();
        for (ReferenciaEdicaoOriginalPaniniDTO referencia : dto.referencias()) {
            GrupoSerie grupo = new GrupoSerie(normalizarSerie(referencia.serie()), referencia.anoSerie());
            grupos.computeIfAbsent(grupo, ignorado -> new ArrayList<>()).add(referencia);
        }

        Map<Integer, ResolucaoReferenciaLote> resolucoes = resolverGruposComicVine(grupos);
        Map<String, CandidatoEdicaoOriginalPaniniDTO> candidatosPorEdicaoExterna = new LinkedHashMap<>();
        List<ResultadoEdicaoOriginalPaniniDTO> resultados = new ArrayList<>();
        for (ReferenciaEdicaoOriginalPaniniDTO referencia : dto.referencias()) {
            ResolucaoReferenciaLote resolucao = resolucoes.get(referencia.indice());
            if (resolucao == null || resolucao.erro() != null) {
                resultados.add(new ResultadoEdicaoOriginalPaniniDTO(
                        referencia.indice(), null,
                        resolucao == null ? "A referência não foi processada." : resolucao.erro()));
                continue;
            }
            try {
                EdicaoComicVineRespostaDTO externa = resolucao.resolucao().edicao();
                CandidatoEdicaoOriginalPaniniDTO candidato = candidatosPorEdicaoExterna.get(externa.idExterno());
                if (candidato == null) {
                    CadastroEdicaoOriginalPaniniDTO cadastro = new CadastroEdicaoOriginalPaniniDTO(
                            dto.urlPanini(), referencia.serie(), referencia.anoSerie(), referencia.numero());
                    Edicao edicao = localizarOuCriarEdicaoComicVine(
                            externa, resolucao.resolucao().volume(), cadastro,
                            referencia.edicaoExistenteId());
                    candidato = paraCandidato(edicao);
                    candidatosPorEdicaoExterna.put(externa.idExterno(), candidato);
                }
                resultados.add(new ResultadoEdicaoOriginalPaniniDTO(referencia.indice(), candidato, null));
            } catch (RuntimeException excecao) {
                resultados.add(new ResultadoEdicaoOriginalPaniniDTO(
                        referencia.indice(), null, mensagemErro(excecao)));
            }
        }
        return new ResultadoCadastroEdicoesOriginaisPaniniDTO(resultados);
    }

    @Transactional
    public ResultadoCadastroEdicaoBrasileiraPaniniDTO cadastrarEdicaoBrasileira(
            CadastroEdicaoBrasileiraPaniniDTO dto) {
        PreviaConteudoOriginalPaniniDTO previa = analisar(dto.urlPanini());
        var produto = previa.produto();
        if (produto == null || produto.sku() == null || produto.sku().isBlank()) {
            throw new RegraNegocioException("A página da Panini não informou um SKU para identificar o produto.");
        }

        List<String> avisos = new ArrayList<>();
        Serie serie = resolverSerieBrasileiraDestino(dto, previa);

        var porSku = edicaoRepository.buscarPorOrigemExterna(FONTE_PANINI, produto.sku());
        if (porSku.isPresent() && !porSku.get().getSerie().getId().equals(serie.getId())) {
            throw new RegraNegocioException(
                    "Este produto da Panini já está vinculado a outra coleção. Revise a coleção de destino.");
        }
        var porNumero = edicaoRepository.buscarPorNumeroESerie(dto.numero(), serie.getId());
        Edicao edicao = porSku.or(() -> porNumero).orElse(null);
        boolean criada = edicao == null;
        if (criada) {
            edicao = new Edicao();
            edicao.setSerie(serie);
            edicao.setNumero(dto.numero().trim());
            edicao.setFonteExterna(FONTE_PANINI);
            edicao.setIdExterno(produto.sku());
        } else {
            avisos.add("A edição já existia e recebeu apenas os dados ausentes da Panini.");
            if (edicao.getFonteExterna() == null && edicao.getIdExterno() == null) {
                edicao.setFonteExterna(FONTE_PANINI);
                edicao.setIdExterno(produto.sku());
            }
        }

        aplicarDadosProdutoPanini(edicao, dto, previa);
        boolean capaArmazenada = false;
        if ((edicao.getUrlCapa() == null || edicao.getUrlCapa().isBlank())
                && produto.urlCapa() != null && !produto.urlCapa().isBlank()) {
            try {
                edicao.setUrlCapa(armazenamentoImagemService.salvarCapaPorUrl(produto.urlCapa()).urlImagem());
                capaArmazenada = true;
            } catch (RuntimeException excecao) {
                edicao.setUrlCapa(produto.urlCapa());
                avisos.add("A capa oficial foi vinculada pela URL da Panini, mas não pôde ser copiada para o armazenamento próprio.");
            }
        }
        if (criada) {
            edicaoRepository.persist(edicao);
        }
        publicarEdicaoPaniniNoFeed(edicao, avisos);
        return new ResultadoCadastroEdicaoBrasileiraPaniniDTO(
                edicaoMapper.paraResposta(edicao), criada, capaArmazenada, avisos);
    }

    void publicarEdicaoPaniniNoFeed(Edicao edicao, List<String> avisos) {
        try {
            if (edicao.getId() == null
                    || postagemFeedRepository.existePostagemSistemaPorEdicaoCatalogo(edicao.getId())) {
                return;
            }
            var usuario = usuarioAutenticadoService.obterUsuario();
            String nome = usuario.getNome() == null || usuario.getNome().isBlank()
                    ? "Um colaborador" : usuario.getNome().trim();
            String tituloSerie = edicao.getSerie() == null || edicao.getSerie().getTitulo() == null
                    ? "uma edição" : edicao.getSerie().getTitulo().trim();
            String numero = edicao.getNumero() == null || edicao.getNumero().isBlank()
                    ? "" : " #" + edicao.getNumero().trim();
            PostagemFeed postagem = new PostagemFeed();
            postagem.setUsuario(usuario);
            postagem.setSistema(true);
            postagem.setConteudo(limitar(nome + " adicionou " + tituloSerie + numero
                    + " ao catálogo pela Panini.", 2000));
            postagem.setUrlImagem(limitar(edicao.getUrlCapa(), 1000));
            postagem.setSerieCatalogo(edicao.getSerie());
            postagem.setEdicaoLancamento(edicao);
            postagemFeedRepository.persist(postagem);
        } catch (RuntimeException excecao) {
            avisos.add("A edição foi cadastrada, mas a novidade não pôde ser publicada no feed: "
                    + mensagemErro(excecao));
        }
    }

    private String limitar(String texto, int tamanho) {
        if (texto == null) return null;
        String valor = texto.trim();
        return valor.length() <= tamanho ? valor : valor.substring(0, tamanho);
    }

    Serie resolverSerieBrasileiraDestino(
            CadastroEdicaoBrasileiraPaniniDTO dto,
            PreviaConteudoOriginalPaniniDTO previa) {
        if (dto.serieId() != null) {
            Serie serie = serieRepository.findByIdOptional(dto.serieId())
                    .orElseThrow(() -> new RecursoNaoEncontradoException("A coleção de destino não foi encontrada."));
            if (serie.getTipoSerie() != TipoSerie.BRASILEIRA) {
                throw new RegraNegocioException("Selecione uma coleção brasileira como destino.");
            }
            return serie;
        }
        if (!Boolean.TRUE.equals(dto.criarNovaSerie())) {
            throw new RegraNegocioException("Selecione a coleção já cadastrada ou confirme a criação de uma nova coleção.");
        }
        if (dto.tituloSerie() == null || dto.tituloSerie().isBlank()) {
            throw new RegraNegocioException("Informe o título da nova coleção.");
        }

        Editora editora = editoraRepository.buscarPorNome("Panini").orElseGet(() -> {
            Editora nova = new Editora();
            nova.setNome("Panini");
            nova.setFonteExterna(FONTE_PANINI);
            nova.setIdExterno("panini");
            editoraRepository.persist(nova);
            return nova;
        });
        var serieExistente = serieRepository.buscarPorTituloEEditoraEVolume(
                dto.tituloSerie(), editora.getId(), dto.volumeSerie());
        if (serieExistente.isPresent()) {
            Serie serie = serieExistente.get();
            if (serie.getTipoSerie() != TipoSerie.BRASILEIRA) {
                throw new RegraNegocioException(
                        "Já existe uma coleção estrangeira com esse título, editora e volume.");
            }
            return serie;
        }
        Serie nova = new Serie();
        nova.setTitulo(dto.tituloSerie().trim());
        nova.setVolume(dto.volumeSerie());
        nova.setAnoInicio(dto.dataPublicacao() == null ? null : dto.dataPublicacao().getYear());
        nova.setTipoSerie(TipoSerie.BRASILEIRA);
        nova.setEditora(editora);
        nova.setFonteExterna(FONTE_PANINI);
        nova.setIdExterno("serie:" + normalizar(dto.tituloSerie())
                + (dto.volumeSerie() == null ? "" : ":v" + dto.volumeSerie()));
        nova.setUrlOrigem(previa.urlPanini());
        serieRepository.persist(nova);
        return nova;
    }

    @Transactional
    public PreviaConteudoOriginalPaniniDTO analisar(String url) {
        URI uri = validarUrlPanini(url);
        String html = carregarPagina(uri);
        ConteudoOriginalPaniniParser.PaginaPanini pagina = parser.extrair(html);
        if ((pagina.conteudoOriginal() == null || pagina.conteudoOriginal().isBlank())
                && (pagina.produto() == null || pagina.produto().sku() == null)) {
            throw new RegraNegocioException("A página informada não possui dados de produto nem Conteúdo original.");
        }

        Map<GrupoSerie, List<Edicao>> edicoesCatalogadasPorSerie = new LinkedHashMap<>();
        List<ReferenciaConteudoOriginalPaniniDTO> referencias = pagina.referencias().stream()
                .map(referencia -> {
                    List<CandidatoEdicaoOriginalPaniniDTO> candidatos = buscarCandidatos(
                            referencia, edicoesCatalogadasPorSerie);
                    String status = referencia.serie() == null ? "NAO_INTERPRETADA"
                            : candidatos.isEmpty() ? "NAO_ENCONTRADA"
                            : candidatos.size() == 1 ? "ENCONTRADA" : "AMBIGUA";
                    return new ReferenciaConteudoOriginalPaniniDTO(
                            pagina.referencias().indexOf(referencia),
                            referencia.textoOriginal(),
                            referencia.serie(),
                            referencia.anoSerie(),
                            referencia.numero(),
                            referencia.complemento(),
                            status,
                            candidatos);
                })
                .toList();

        var produto = pagina.produto();
        var produtoDto = produto == null ? null : new PreviaConteudoOriginalPaniniDTO.ProdutoPaniniDTO(
                produto.tituloSerieSugerido(), produto.numeroSugerido(), produto.numeroAlternativo(),
                produto.descricao(), produto.urlCapa(), produto.sku(), produto.isbn(), produto.preco(),
                produto.dataDisponibilidade(), produto.quantidadePaginas(), produto.formato(),
                produto.classificacaoEtaria(), produto.categoria(), produto.marca(), produto.autores());
        return new PreviaConteudoOriginalPaniniDTO(
                uri.toString(), pagina.titulo(), pagina.conteudoOriginal(), referencias, produtoDto);
    }

    private void aplicarDadosProdutoPanini(
            Edicao edicao,
            CadastroEdicaoBrasileiraPaniniDTO dto,
            PreviaConteudoOriginalPaniniDTO previa) {
        var produto = previa.produto();
        copiarSeVazio(edicao.getTitulo(), dto.tituloEdicao(), edicao::setTitulo);
        copiarSeVazio(edicao.getDescricao(), dto.descricao(), edicao::setDescricao);
        copiarSeVazio(edicao.getDescricaoOriginal(), dto.descricao(), edicao::setDescricaoOriginal);
        copiarSeVazio(edicao.getDescricaoPortugues(), dto.descricao(), edicao::setDescricaoPortugues);
        if (edicao.getDataPublicacao() == null) edicao.setDataPublicacao(dto.dataPublicacao());
        if (edicao.getDataDisponibilidadeLoja() == null) edicao.setDataDisponibilidadeLoja(dto.dataPublicacao());
        copiarSeVazio(edicao.getCodigoBarras(), dto.codigoBarras(), edicao::setCodigoBarras);
        if (edicao.getQuantidadePaginas() == null) edicao.setQuantidadePaginas(dto.quantidadePaginas());
        if (edicao.getPrecoCapa() == null) edicao.setPrecoCapa(dto.precoCapa());
        copiarSeVazio(edicao.getFormato(), dto.formato(), edicao::setFormato);
        copiarSeVazio(edicao.getUrlOrigem(), previa.urlPanini(), edicao::setUrlOrigem);
        if (edicao.getFonteExterna() == null || edicao.getFonteExterna().isBlank()) {
            edicao.setFonteExterna(FONTE_PANINI);
            edicao.setIdExterno(produto.sku());
        }
    }

    private void copiarSeVazio(String atual, String novoValor, java.util.function.Consumer<String> destino) {
        if ((atual == null || atual.isBlank()) && novoValor != null && !novoValor.isBlank()) {
            destino.accept(novoValor.trim());
        }
    }

    @Transactional
    public ResultadoCadastroConteudoOriginalPaniniDTO cadastrar(CadastroConteudoOriginalPaniniDTO dto) {
        URI uri = validarUrlPanini(dto.urlPanini());
        Edicao brasileira = buscarEdicao(dto.edicaoBrasileiraId());
        if (brasileira.getSerie().getTipoSerie() != TipoSerie.BRASILEIRA) {
            throw new RegraNegocioException("A edição de destino precisa pertencer ao catálogo brasileiro.");
        }

        int cadastrados = 0;
        int jaExistentes = 0;
        Set<Long> idsProcessados = new LinkedHashSet<>();
        for (CadastroConteudoOriginalPaniniDTO.VinculoConteudoOriginalPaniniDTO vinculo : dto.vinculos()) {
            if (!idsProcessados.add(vinculo.edicaoOriginalId())) {
                continue;
            }
            Edicao original = buscarEdicao(vinculo.edicaoOriginalId());
            if (original.getSerie().getTipoSerie() != TipoSerie.ESTRANGEIRA) {
                throw new RegraNegocioException("A edição original de ID " + original.getId() + " não é estrangeira.");
            }
            if (publicacaoRelacionadaRepository.existePorOrigemDestinoTipo(
                    original.getId(), brasileira.getId(), TipoPublicacaoRelacionada.PUBLICADA_NO_BRASIL)) {
                jaExistentes++;
                continue;
            }

            PublicacaoRelacionada publicacao = new PublicacaoRelacionada();
            publicacao.setEdicaoOrigem(original);
            publicacao.setEdicaoDestino(brasileira);
            publicacao.setTipo(TipoPublicacaoRelacionada.PUBLICADA_NO_BRASIL);
            publicacao.setFonteExterna(FONTE_PANINI);
            publicacao.setUrlOrigem(uri.toString());
            publicacao.setObservacoes("Referência declarada pela Panini: " + vinculo.referenciaOriginal().trim());
            publicacaoRelacionadaRepository.persist(publicacao);
            cadastrados++;
        }
        return new ResultadoCadastroConteudoOriginalPaniniDTO(cadastrados, jaExistentes);
    }

    private List<CandidatoEdicaoOriginalPaniniDTO> buscarCandidatos(
            ConteudoOriginalPaniniParser.ReferenciaExtraida referencia,
            Map<GrupoSerie, List<Edicao>> edicoesCatalogadasPorSerie) {
        if (referencia.serie() == null || referencia.numero() == null) {
            return List.of();
        }
        GrupoSerie grupo = new GrupoSerie(normalizarSerie(referencia.serie()), referencia.anoSerie());
        List<Edicao> edicoesDaSerie = edicoesCatalogadasPorSerie.computeIfAbsent(grupo,
                ignorado -> variantesTituloSerie(referencia.serie(), referencia.anoSerie()).stream()
                        .flatMap(titulo -> edicaoRepository
                                .buscarPorIdentidadeSerieEstrangeira(titulo, null).stream())
                        .collect(java.util.stream.Collectors.collectingAndThen(
                                java.util.stream.Collectors.toMap(
                                        Edicao::getId,
                                        edicao -> edicao,
                                        (primeira, repetida) -> primeira,
                                        LinkedHashMap::new),
                                mapa -> new ArrayList<>(mapa.values()))));
        String numeroEsperado = normalizarNumero(numeroComicVine(
                referencia.serie(), referencia.anoSerie(), referencia.numero()));
        return edicoesDaSerie.stream()
                .filter(edicao -> normalizarSerie(edicao.getSerie().getTitulo()).equals(normalizarSerie(referencia.serie())))
                .filter(edicao -> normalizarNumero(edicao.getNumero()).equals(numeroEsperado))
                .filter(edicao -> anosCompativeis(
                        referencia.anoSerie(), edicao.getSerie().getAnoInicio()))
                .limit(5)
                .map(edicao -> new CandidatoEdicaoOriginalPaniniDTO(
                        edicao.getId(), edicao.getSerie().getTitulo(), edicao.getNumero(),
                        edicao.getSerie().getAnoInicio(),
                        edicao.getSerie().getEditora() == null ? null : edicao.getSerie().getEditora().getNome(),
                        edicao.getUrlCapa()))
                .toList();
    }

    ResolucaoComicVine resolverEdicaoComicVine(CadastroEdicaoOriginalPaniniDTO dto) {
        try {
            return resolverEdicaoComicVinePeloVolume(dto);
        } catch (RegraNegocioException erroVolume) {
            return resolverEdicaoComicVineDiretamente(dto);
        }
    }

    private ResolucaoComicVine resolverEdicaoComicVinePeloVolume(CadastroEdicaoOriginalPaniniDTO dto) {
        VolumeComicVineRespostaDTO volume = resolverVolumeComicVine(dto.serie(), dto.anoSerie());
        String numeroComicVine = numeroComicVine(dto.serie(), dto.anoSerie(), dto.numero());
        List<EdicaoComicVineRespostaDTO> encontradas = new java.util.ArrayList<>();
        int pagina = 0;
        int totalPaginas = 1;
        do {
            var resposta = integracaoExternaService.buscarEdicoesVolumeComicVine(volume.idExterno(), pagina, 100);
            resposta.itens().stream()
                    .filter(edicao -> normalizarNumero(edicao.numero()).equals(normalizarNumero(numeroComicVine)))
                    .forEach(encontradas::add);
            totalPaginas = resposta.totalPaginas();
            pagina++;
        } while (encontradas.isEmpty() && pagina < totalPaginas && pagina < 20);

        if (encontradas.size() != 1) {
            throw new RegraNegocioException(encontradas.isEmpty()
                    ? "A série foi encontrada na Comic Vine, mas a edição #" + dto.numero() + " não foi localizada."
                    : "A Comic Vine encontrou mais de uma edição #" + dto.numero() + " nesta série.");
        }
        return new ResolucaoComicVine(
                integracaoExternaService.buscarDetalheEdicaoComicVine(encontradas.getFirst().idExterno()),
                volume);
    }

    private ResolucaoComicVine resolverEdicaoComicVineDiretamente(CadastroEdicaoOriginalPaniniDTO dto) {
        EdicaoComicVineRespostaDTO edicao = integracaoExternaService.resolverEdicaoComicVineOriginal(
                        dto.serie(), numeroComicVine(dto.serie(), dto.anoSerie(), dto.numero()),
                        dto.anoSerie(), null)
                .orElseThrow(() -> new RegraNegocioException(
                        "A Comic Vine não localizou diretamente " + dto.serie() + " #" + dto.numero()
                                + (dto.anoSerie() == null ? "." : " para o ano " + dto.anoSerie() + ".")));
        if (edicao.idVolume() == null || edicao.idVolume().isBlank()) {
            throw new RegraNegocioException(
                    "A Comic Vine encontrou " + dto.serie() + " #" + dto.numero()
                            + ", mas não informou o volume dessa edição.");
        }
        VolumeComicVineRespostaDTO volume = integracaoExternaService
                .buscarDetalheVolumeComicVine(edicao.idVolume());
        return new ResolucaoComicVine(edicao, volume);
    }

    private Map<Integer, ResolucaoReferenciaLote> resolverGruposComicVine(
            Map<GrupoSerie, List<ReferenciaEdicaoOriginalPaniniDTO>> grupos) {
        Map<Integer, ResolucaoReferenciaLote> resultados = new LinkedHashMap<>();
        for (List<ReferenciaEdicaoOriginalPaniniDTO> referencias : grupos.values()) {
            resultados.putAll(resolverGrupoComicVine(referencias));
        }
        return resultados;
    }

    private Map<Integer, ResolucaoReferenciaLote> resolverGrupoComicVine(
            List<ReferenciaEdicaoOriginalPaniniDTO> referencias) {
        Map<Integer, ResolucaoReferenciaLote> resultados = new LinkedHashMap<>();
        ReferenciaEdicaoOriginalPaniniDTO primeira = referencias.getFirst();
        try {
            Set<String> numerosPendentes = referencias.stream()
                    .map(referencia -> normalizarNumero(numeroComicVine(
                            referencia.serie(), referencia.anoSerie(), referencia.numero())))
                    .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
            VolumeComicVineRespostaDTO volume = resolverVolumeComicVine(
                    primeira.serie(), primeira.anoSerie(), numerosPendentes);
            Map<String, List<EdicaoComicVineRespostaDTO>> edicoesPorNumero = new LinkedHashMap<>();
            int pagina = 0;
            int totalPaginas = 1;
            do {
                var resposta = integracaoExternaService.buscarEdicoesVolumeComicVine(
                        volume.idExterno(), pagina, 100);
                for (EdicaoComicVineRespostaDTO edicao : resposta.itens()) {
                    String numero = normalizarNumero(edicao.numero());
                    if (numerosPendentes.contains(numero)) {
                        edicoesPorNumero.computeIfAbsent(numero, ignorado -> new ArrayList<>()).add(edicao);
                    }
                }
                numerosPendentes.removeIf(edicoesPorNumero::containsKey);
                totalPaginas = resposta.totalPaginas();
                pagina++;
            } while (!numerosPendentes.isEmpty() && pagina < totalPaginas && pagina < 20);

            Map<String, ResolucaoComicVine> detalhesPorNumero = new LinkedHashMap<>();
            for (ReferenciaEdicaoOriginalPaniniDTO referencia : referencias) {
                String numero = normalizarNumero(numeroComicVine(
                        referencia.serie(), referencia.anoSerie(), referencia.numero()));
                List<EdicaoComicVineRespostaDTO> encontradas = edicoesPorNumero.getOrDefault(numero, List.of());
                if (encontradas.size() != 1) {
                    try {
                        CadastroEdicaoOriginalPaniniDTO cadastro = new CadastroEdicaoOriginalPaniniDTO(
                                "https://panini.com.br/", referencia.serie(),
                                referencia.anoSerie(), referencia.numero());
                        resultados.put(referencia.indice(), new ResolucaoReferenciaLote(
                                resolverEdicaoComicVine(cadastro), null));
                    } catch (RuntimeException excecao) {
                        String erro = encontradas.isEmpty()
                                ? mensagemErro(excecao)
                                : "A Comic Vine encontrou mais de uma edição #" + referencia.numero()
                                        + " nesta série.";
                        resultados.put(referencia.indice(), new ResolucaoReferenciaLote(null, erro));
                    }
                    continue;
                }
                try {
                    ResolucaoComicVine resolucao = detalhesPorNumero.computeIfAbsent(numero, ignorado ->
                            new ResolucaoComicVine(encontradas.getFirst(), volume));
                    resultados.put(referencia.indice(), new ResolucaoReferenciaLote(resolucao, null));
                } catch (RuntimeException excecao) {
                    resultados.put(referencia.indice(), new ResolucaoReferenciaLote(null, mensagemErro(excecao)));
                }
            }
        } catch (RuntimeException excecao) {
            if (ehLimiteComicVine(excecao)) {
                String erro = mensagemErro(excecao);
                for (ReferenciaEdicaoOriginalPaniniDTO referencia : referencias) {
                    resultados.put(referencia.indice(), new ResolucaoReferenciaLote(null, erro));
                }
                return resultados;
            }
            for (ReferenciaEdicaoOriginalPaniniDTO referencia : referencias) {
                try {
                    CadastroEdicaoOriginalPaniniDTO cadastro = new CadastroEdicaoOriginalPaniniDTO(
                            "https://panini.com.br/", referencia.serie(),
                            referencia.anoSerie(), referencia.numero());
                    resultados.put(referencia.indice(),
                            new ResolucaoReferenciaLote(resolverEdicaoComicVine(cadastro), null));
                } catch (RuntimeException erroReferencia) {
                    resultados.put(referencia.indice(),
                            new ResolucaoReferenciaLote(null, mensagemErro(erroReferencia)));
                }
            }
        }
        return resultados;
    }

    private boolean ehLimiteComicVine(Throwable excecao) {
        String mensagem = mensagemErro(excecao).toLowerCase(Locale.ROOT);
        return mensagem.contains("status: 420")
                || mensagem.contains("status: 429")
                || mensagem.contains("limitou temporariamente");
    }

    private VolumeComicVineRespostaDTO resolverVolumeComicVine(String serie, Integer anoSerie) {
        return resolverVolumeComicVine(serie, anoSerie, Set.of());
    }

    VolumeComicVineRespostaDTO resolverVolumeComicVine(
            String serie, Integer anoSerie, Set<String> numerosEsperados) {
        List<VolumeComicVineRespostaDTO> volumesPorTitulo = integracaoExternaService
                .buscarVolumesComicVine(serie, 0, 100).itens().stream()
                .filter(volume -> normalizarSerie(volume.titulo()).equals(normalizarSerie(serie)))
                .collect(java.util.stream.Collectors.toMap(
                        VolumeComicVineRespostaDTO::idExterno,
                        volume -> volume,
                        (primeiro, repetido) -> primeiro,
                        LinkedHashMap::new))
                .values().stream().toList();
        List<VolumeComicVineRespostaDTO> volumes = anoSerie == null
                ? volumesPorTitulo
                : volumesPorTitulo.stream()
                        .filter(volume -> anoSerie.equals(volume.anoInicio()))
                        .toList();
        if (volumes.isEmpty() && anoSerie != null) {
            volumes = volumesPorTitulo.stream()
                    .filter(volume -> volume.anoInicio() != null
                            && Math.abs(volume.anoInicio() - anoSerie) == 1)
                    .toList();
        }
        if (volumes.isEmpty() && !numerosEsperados.isEmpty()) {
            volumes = volumesPorTitulo.stream()
                    .filter(volume -> volumeContemNumeros(volume, numerosEsperados))
                    .toList();
        }
        if (volumes.size() > 1 && !numerosEsperados.isEmpty()) {
            List<VolumeComicVineRespostaDTO> compativeis = volumes.stream()
                    .filter(volume -> volumeContemNumeros(volume, numerosEsperados))
                    .toList();
            if (compativeis.size() == 1) {
                return compativeis.getFirst();
            }
            volumes = compativeis;
        }
        if (volumes.size() != 1 && !numerosEsperados.isEmpty()) {
            var inferido = inferirVolumePelasEdicoes(serie, anoSerie, numerosEsperados, volumesPorTitulo);
            if (inferido != null) {
                return inferido;
            }
        }
        if (volumes.size() != 1) {
            throw new RegraNegocioException(volumes.isEmpty()
                    ? "A Comic Vine não encontrou um volume único compatível com a série e o ano informados pela Panini."
                    : "A Comic Vine encontrou mais de uma série possível, mesmo após conferir todas as edições informadas pela Panini.");
        }
        return volumes.getFirst();
    }

    private VolumeComicVineRespostaDTO inferirVolumePelasEdicoes(
            String serie,
            Integer anoSerie,
            Set<String> numerosEsperados,
            List<VolumeComicVineRespostaDTO> volumesConhecidos) {
        String numeroAmostra = numerosEsperados.iterator().next();
        var edicao = integracaoExternaService.resolverEdicaoComicVineOriginal(
                serie, numeroAmostra, anoSerie, null).orElse(null);
        if (edicao == null || edicao.idVolume() == null || edicao.idVolume().isBlank()) {
            return null;
        }
        VolumeComicVineRespostaDTO volume = volumesConhecidos.stream()
                .filter(item -> edicao.idVolume().equals(item.idExterno()))
                .findFirst()
                .orElseGet(() -> integracaoExternaService.buscarDetalheVolumeComicVine(edicao.idVolume()));
        return volumeContemNumeros(volume, numerosEsperados) ? volume : null;
    }

    private boolean volumeContemNumeros(
            VolumeComicVineRespostaDTO volume, Set<String> numerosEsperados) {
        Set<String> encontrados = new LinkedHashSet<>();
        int pagina = 0;
        int totalPaginas = 1;
        do {
            var resposta = integracaoExternaService.buscarEdicoesVolumeComicVine(
                    volume.idExterno(), pagina, 100);
            resposta.itens().stream()
                    .map(edicao -> normalizarNumero(edicao.numero()))
                    .filter(numerosEsperados::contains)
                    .forEach(encontrados::add);
            totalPaginas = resposta.totalPaginas();
            pagina++;
        } while (!encontrados.containsAll(numerosEsperados)
                && pagina < totalPaginas && pagina < 20);
        return encontrados.containsAll(numerosEsperados);
    }

    private void validarReferenciasLote(
            List<ReferenciaEdicaoOriginalPaniniDTO> referencias,
            PreviaConteudoOriginalPaniniDTO previa) {
        Set<Integer> indices = new LinkedHashSet<>();
        for (ReferenciaEdicaoOriginalPaniniDTO referencia : referencias) {
            if (!indices.add(referencia.indice())) {
                throw new RegraNegocioException("A lista possui referências duplicadas.");
            }
            boolean declarada = previa.referencias().stream().anyMatch(item ->
                    normalizar(item.serie()).equals(normalizar(referencia.serie()))
                            && Objects.equals(item.anoSerie(), referencia.anoSerie())
                            && normalizar(item.numero()).equals(normalizar(referencia.numero())));
            if (!declarada) {
                throw new RegraNegocioException(
                        "A referência #" + referencia.indice() + " não consta no conteúdo original da Panini.");
            }
        }
    }

    private String mensagemErro(Throwable excecao) {
        Throwable atual = excecao;
        while (atual.getCause() != null) {
            atual = atual.getCause();
        }
        return atual.getMessage() == null || atual.getMessage().isBlank()
                ? "Não foi possível resolver esta referência na Comic Vine."
                : atual.getMessage();
    }

    Edicao localizarOuCriarEdicaoComicVine(
            EdicaoComicVineRespostaDTO externa,
            VolumeComicVineRespostaDTO volume,
            CadastroEdicaoOriginalPaniniDTO dto,
            Long edicaoExistenteId) {
        Edicao existente = edicaoExistenteId == null
                ? edicaoRepository.buscarPorOrigemExterna("COMICVINE", externa.idExterno()).orElse(null)
                : edicaoRepository.findByIdOptional(edicaoExistenteId)
                        .orElseThrow(() -> new RecursoNaoEncontradoException(
                                "A edição existente indicada para receber a capa não foi encontrada."));
        if (existente == null) {
            return criarEdicaoComicVine(externa, volume, dto);
        }
        validarIdentidadeEdicaoComicVine(existente, externa, volume, dto);
        if (edicaoExistenteId != null
                && (existente.getUrlCapa() == null || existente.getUrlCapa().isBlank())
                && (externa.urlImagem() == null || externa.urlImagem().isBlank())) {
            throw new RegraNegocioException("A Comic Vine confirmou a edição, mas não informou uma capa.");
        }
        enriquecerEdicaoComicVine(existente, externa);
        return existente;
    }

    private void validarIdentidadeEdicaoComicVine(
            Edicao edicao,
            EdicaoComicVineRespostaDTO externa,
            VolumeComicVineRespostaDTO volume,
            CadastroEdicaoOriginalPaniniDTO dto) {
        Serie serie = edicao.getSerie();
        String tituloComicVine = externa.nomeVolume() == null || externa.nomeVolume().isBlank()
                ? volume.titulo() : externa.nomeVolume();
        String editoraComicVine = externa.editora() == null || externa.editora().isBlank()
                ? volume.editora() : externa.editora();
        String numeroComicVine = numeroComicVine(dto.serie(), dto.anoSerie(), dto.numero());

        boolean identidadeValida = serie != null
                && serie.getTipoSerie() == TipoSerie.ESTRANGEIRA
                && normalizarSerie(serie.getTitulo()).equals(normalizarSerie(dto.serie()))
                && normalizarSerie(serie.getTitulo()).equals(normalizarSerie(tituloComicVine))
                && normalizarNumero(edicao.getNumero()).equals(normalizarNumero(dto.numero()))
                && normalizarNumero(externa.numero()).equals(normalizarNumero(numeroComicVine))
                && anosCompativeis(dto.anoSerie(), serie.getAnoInicio())
                && anosCompativeis(dto.anoSerie(), volume.anoInicio())
                && anosCompativeis(serie.getAnoInicio(), volume.anoInicio())
                && serie.getEditora() != null
                && editorasCompativeis(serie.getEditora().getNome(), editoraComicVine);
        if (!identidadeValida) {
            throw new RegraNegocioException(
                    "A edição encontrada na Comic Vine não corresponde exatamente ao título, editora, volume, ano e número cadastrados.");
        }
    }

    private void enriquecerEdicaoComicVine(Edicao edicao, EdicaoComicVineRespostaDTO externa) {
        copiarSeVazio(edicao.getTitulo(), externa.titulo(), edicao::setTitulo);
        copiarSeVazio(edicao.getNomeVolume(), externa.nomeVolume(), edicao::setNomeVolume);
        copiarSeVazio(edicao.getDescricao(), limitar(externa.descricaoPortugues(), 2000), edicao::setDescricao);
        copiarSeVazio(edicao.getDescricaoOriginal(), limitar(externa.descricaoOriginal(), 4000), edicao::setDescricaoOriginal);
        copiarSeVazio(edicao.getDescricaoPortugues(), limitar(externa.descricaoPortugues(), 4000), edicao::setDescricaoPortugues);
        copiarSeVazio(edicao.getUrlCapa(), externa.urlImagem(), edicao::setUrlCapa);
        copiarSeVazio(edicao.getIdComicVine(), externa.idExterno(), edicao::setIdComicVine);
        copiarSeVazio(edicao.getUrlComicVine(), externa.urlOrigem(), edicao::setUrlComicVine);
        copiarSeVazio(edicao.getUrlOrigem(), externa.urlOrigem(), edicao::setUrlOrigem);
        if (edicao.getDataCobertura() == null) {
            edicao.setDataCobertura(data(externa.dataCapa()));
        }
        if (edicao.getDataDisponibilidadeLoja() == null) {
            edicao.setDataDisponibilidadeLoja(data(externa.dataVenda()));
        }
        if (edicao.getDataPublicacao() == null) {
            edicao.setDataPublicacao(edicao.getDataCobertura() != null
                    ? edicao.getDataCobertura() : edicao.getDataDisponibilidadeLoja());
        }
    }

    private boolean anosCompativeis(Integer primeiro, Integer segundo) {
        return primeiro == null || segundo == null || Math.abs(primeiro - segundo) <= 1;
    }

    private boolean editorasCompativeis(String primeira, String segunda) {
        if (primeira == null || segunda == null || primeira.isBlank() || segunda.isBlank()) {
            return false;
        }
        return normalizarEditora(primeira).equals(normalizarEditora(segunda));
    }

    private String normalizarEditora(String valor) {
        return normalizar(valor).replaceAll(
                "(?:publishing|entertainment|comics|comic|group|incorporated|inc)+$", "");
    }

    private Edicao criarEdicaoComicVine(
            EdicaoComicVineRespostaDTO externa,
            VolumeComicVineRespostaDTO volume,
            CadastroEdicaoOriginalPaniniDTO dto) {
        String nomeEditora = externa.editora() == null || externa.editora().isBlank()
                ? volume.editora() : externa.editora();
        if (nomeEditora == null || nomeEditora.isBlank()) {
            throw new RegraNegocioException("A Comic Vine não informou a editora desta edição.");
        }
        Editora editora = editoraRepository.buscarPorNome(nomeEditora).orElseGet(() -> {
            Editora nova = new Editora();
            nova.setNome(nomeEditora.trim());
            nova.setFonteExterna("COMICVINE");
            nova.setIdExterno("publisher:" + normalizar(nomeEditora));
            editoraRepository.persist(nova);
            return nova;
        });
        String tituloSerie = externa.nomeVolume() == null || externa.nomeVolume().isBlank()
                ? volume.titulo() : externa.nomeVolume().trim();
        Serie serie = localizarSerieEstrangeiraExistente(tituloSerie, dto, editora.getId());
        if (serie == null) {
            serie = new Serie();
            serie.setTitulo(tituloSerie);
            serie.setAnoInicio(dto.anoSerie());
            serie.setTipoSerie(TipoSerie.ESTRANGEIRA);
            serie.setEditora(editora);
            serie.setFonteExterna("COMICVINE");
            serie.setIdExterno(externa.idVolume() == null ? volume.idExterno() : externa.idVolume());
            serie.setUrlOrigem(volume.urlOrigem());
            serieRepository.persist(serie);
        }
        Serie serieDestino = serie;
        return edicaoRepository.buscarPorNumeroESerie(dto.numero(), serieDestino.getId()).orElseGet(() -> {
            Edicao nova = new Edicao();
            nova.setSerie(serieDestino);
            nova.setNumero(dto.numero());
            nova.setTitulo(externa.titulo());
            nova.setNomeVolume(externa.nomeVolume());
            nova.setDescricao(limitar(externa.descricaoPortugues(), 2000));
            nova.setDescricaoOriginal(limitar(externa.descricaoOriginal(), 4000));
            nova.setDescricaoPortugues(limitar(externa.descricaoPortugues(), 4000));
            nova.setDataCobertura(data(externa.dataCapa()));
            nova.setDataDisponibilidadeLoja(data(externa.dataVenda()));
            nova.setDataPublicacao(nova.getDataCobertura() != null ? nova.getDataCobertura() : nova.getDataDisponibilidadeLoja());
            nova.setUrlCapa(externa.urlImagem());
            nova.setFonteExterna("COMICVINE");
            nova.setIdExterno(externa.idExterno());
            nova.setIdComicVine(externa.idExterno());
            nova.setUrlComicVine(externa.urlOrigem());
            nova.setUrlOrigem(externa.urlOrigem());
            edicaoRepository.persist(nova);
            return nova;
        });
    }

    private Serie localizarSerieEstrangeiraExistente(
            String tituloComicVine,
            CadastroEdicaoOriginalPaniniDTO dto,
            Long editoraId) {
        LinkedHashMap<Long, Serie> candidatas = new LinkedHashMap<>();
        LinkedHashSet<String> titulos = new LinkedHashSet<>(variantesTituloSerie(dto.serie(), dto.anoSerie()));
        titulos.addAll(variantesTituloSerie(tituloComicVine, dto.anoSerie()));
        for (String titulo : titulos) {
            for (Serie serie : serieRepository.buscarTodasPorTituloEEditoraEVolume(titulo, editoraId, null)) {
                if (serie.getTipoSerie() == TipoSerie.ESTRANGEIRA
                        && normalizarSerie(serie.getTitulo()).equals(normalizarSerie(dto.serie()))
                        && normalizarSerie(serie.getTitulo()).equals(normalizarSerie(tituloComicVine))
                        && anosCompativeis(dto.anoSerie(), serie.getAnoInicio())) {
                    candidatas.put(serie.getId(), serie);
                }
            }
        }
        if (candidatas.size() > 1 && dto.anoSerie() != null) {
            List<Serie> anoExato = candidatas.values().stream()
                    .filter(serie -> dto.anoSerie().equals(serie.getAnoInicio()))
                    .toList();
            if (anoExato.size() == 1) {
                return anoExato.getFirst();
            }
        }
        if (candidatas.size() > 1) {
            throw new RegraNegocioException(
                    "Mais de uma coleção estrangeira do catálogo corresponde à série informada pela Panini.");
        }
        return candidatas.values().stream().findFirst().orElse(null);
    }

    private CandidatoEdicaoOriginalPaniniDTO paraCandidato(Edicao edicao) {
        return new CandidatoEdicaoOriginalPaniniDTO(
                edicao.getId(), edicao.getSerie().getTitulo(), edicao.getNumero(),
                edicao.getSerie().getAnoInicio(), edicao.getSerie().getEditora().getNome(), edicao.getUrlCapa());
    }

    private java.time.LocalDate data(String valor) {
        try {
            return valor == null || valor.isBlank() ? null : java.time.LocalDate.parse(valor);
        } catch (java.time.format.DateTimeParseException excecao) {
            return null;
        }
    }

    private String carregarPagina(URI uri) {
        URI atual = uri;
        try {
            for (int redirecionamentos = 0; redirecionamentos <= 3; redirecionamentos++) {
                HttpRequest requisicao = HttpRequest.newBuilder(atual)
                        .timeout(Duration.ofSeconds(20))
                        .header("User-Agent", "Mozilla/5.0 (compatible; ColecionaHQ/1.0)")
                        .header("Accept", "text/html,application/xhtml+xml")
                        .GET()
                        .build();
                HttpResponse<String> resposta = httpClient.send(requisicao,
                        HttpResponse.BodyHandlers.ofString(java.nio.charset.StandardCharsets.UTF_8));
                if (resposta.statusCode() >= 300 && resposta.statusCode() < 400) {
                    String destino = resposta.headers().firstValue("location")
                            .orElseThrow(() -> new RegraNegocioException("Redirecionamento inválido retornado pela Panini."));
                    atual = validarUrlPanini(atual.resolve(destino).toString());
                    continue;
                }
                if (resposta.statusCode() < 200 || resposta.statusCode() >= 300) {
                    throw new RegraNegocioException("A Panini respondeu com status " + resposta.statusCode() + ".");
                }
                return resposta.body();
            }
            throw new RegraNegocioException("A página da Panini redirecionou muitas vezes.");
        } catch (InterruptedException excecao) {
            Thread.currentThread().interrupt();
            throw new RegraNegocioException("A consulta à Panini foi interrompida.");
        } catch (java.io.IOException excecao) {
            throw new RegraNegocioException("Não foi possível consultar a página da Panini.");
        }
    }

    private URI validarUrlPanini(String url) {
        try {
            URI uri = URI.create(url == null ? "" : url.trim());
            String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
            boolean hostPermitido = host.equals("panini.com.br") || host.equals("www.panini.com.br");
            if (!"https".equalsIgnoreCase(uri.getScheme()) || !hostPermitido || uri.getUserInfo() != null
                    || (uri.getPort() != -1 && uri.getPort() != 443)) {
                throw new RegraNegocioException("Informe uma URL HTTPS válida do domínio panini.com.br.");
            }
            return uri;
        } catch (IllegalArgumentException excecao) {
            throw new RegraNegocioException("Informe uma URL HTTPS válida do domínio panini.com.br.");
        }
    }

    private Edicao buscarEdicao(Long id) {
        return edicaoRepository.findByIdOptional(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Edição não encontrada: " + id));
    }

    private String normalizar(String valor) {
        return Normalizer.normalize(valor == null ? "" : valor, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replaceAll("[^a-zA-Z0-9]", "")
                .toLowerCase(Locale.ROOT);
    }

    private String normalizarSerie(String valor) {
        if (valor == null) {
            return normalizar(null);
        }
        return normalizar(valor
                .replaceFirst("(?i)^the\\s+", "")
                .replaceFirst("(?i),\\s*the\\s+", " ")
                .replaceFirst("(?i)^liga\\s+da\\s+justi[cç]a\\s+da\\s+america\\b", "Justice League of America")
                .replaceFirst("(?i)^waht\\s+if\\b", "What If")
                .replaceFirst("(?i)^deective\\s+cmics\\b", "Detective Comics")
                .replaceFirst("(?i)^batman:\\s*shadow\\s+of\\s+the\\s+bat\\b", "Shadow of the Bat")
                .replaceFirst("\\s*\\(\\d{4}\\)\\s*$", "")
                .replaceFirst("(?i),\\s*the\\s*$", ""));
    }

    private Set<String> variantesTituloSerie(String titulo, Integer ano) {
        if (titulo == null || titulo.isBlank()) {
            return Set.of();
        }
        LinkedHashSet<String> variantes = new LinkedHashSet<>();
        String original = titulo.trim();
        String semAno = original.replaceFirst("\\s*\\(\\d{4}\\)\\s*$", "").trim();
        String semArtigo = semAno.replaceFirst("(?i)^the\\s+", "").trim();
        String semArtigoFinal = semArtigo.replaceFirst("(?i),\\s*the\\s*$", "").trim();
        variantes.add(original);
        variantes.add(semAno);
        variantes.add(semArtigoFinal);
        variantes.add("The " + semArtigoFinal);
        variantes.add(semArtigoFinal + ", The");
        if (ano != null) {
            variantes.add(semArtigoFinal + " (" + ano + ")");
            variantes.add(semArtigoFinal + ", The (" + ano + ")");
        }
        variantes.removeIf(String::isBlank);
        return variantes;
    }

    private String normalizarNumero(String valor) {
        if (valor != null && valor.trim().matches("^(?:½|1\\s*/\\s*2|0[.,]5)$")) {
            return "1/2";
        }
        return normalizar(valor);
    }

    private String numeroComicVine(String serie, Integer anoSerie, String numeroPanini) {
        if ("ultimatespiderman".equals(normalizarSerie(serie))
                && Integer.valueOf(2000).equals(anoSerie)
                && "0".equals(normalizarNumero(numeroPanini))) {
            return "1/2";
        }
        return numeroPanini;
    }

    record ResolucaoComicVine(
            EdicaoComicVineRespostaDTO edicao,
            VolumeComicVineRespostaDTO volume) {
    }

    private record GrupoSerie(String serieNormalizada, Integer anoSerie) {
    }

    private record ResolucaoReferenciaLote(ResolucaoComicVine resolucao, String erro) {
    }
}
