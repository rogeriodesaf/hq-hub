package br.com.hqhub.service;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.ArrayList;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.StreamSupport;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import br.com.hqhub.dto.CreditoComicVineRespostaDTO;
import br.com.hqhub.dto.EdicaoComicVineRespostaDTO;
import br.com.hqhub.dto.FonteExternaRespostaDTO;
import br.com.hqhub.dto.PaginaRespostaDTO;
import br.com.hqhub.dto.PessoaComicVineRespostaDTO;
import br.com.hqhub.dto.RespostaBuscaExternaDTO;
import br.com.hqhub.dto.ResultadoBuscaExternaDTO;
import br.com.hqhub.dto.VolumeComicVineRespostaDTO;
import br.com.hqhub.exception.RegraNegocioException;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class IntegracaoExternaService {

    private static final String WIKIPEDIA = "WIKIPEDIA";
    private static final String WIKIDATA = "WIKIDATA";
    private static final String MARVEL = "MARVEL";
    private static final String COMICVINE = "COMICVINE";
    private static final String GCD = "GCD";
    private static final Duration TEMPO_LIMITE_CONEXAO = Duration.ofSeconds(5);
    private static final Duration TEMPO_LIMITE_REQUISICAO = Duration.ofSeconds(15);
    private static final int TAMANHO_PADRAO_COMICVINE = 20;
    private static final int TAMANHO_MAXIMO_COMICVINE = 100;
    private static final int LIMITE_EDICOES_FILTRO_CREDITOS = 250;
    private static final int LIMITE_TRADUCAO_DESCRICAO = 480;
    private static final long INTERVALO_COMICVINE_MILIS = 1_100L;
    private static final Object LIMITE_COMICVINE = new Object();
    private static long proximaConsultaComicVine;

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final Map<String, String> traducoesDescricao = new ConcurrentHashMap<>();

    @ConfigProperty(name = "hqhub.integracoes.marvel.chave-publica")
    Optional<String> marvelChavePublica;

    @ConfigProperty(name = "hqhub.integracoes.marvel.chave-privada")
    Optional<String> marvelChavePrivada;

    @ConfigProperty(name = "hqhub.integracoes.comicvine.chave-api")
    Optional<String> comicVineChaveApi;

    public IntegracaoExternaService(ObjectMapper objectMapper) {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(TEMPO_LIMITE_CONEXAO)
                .build();
        this.objectMapper = objectMapper;
    }

    public List<FonteExternaRespostaDTO> listarFontes() {
        return List.of(
                new FonteExternaRespostaDTO(WIKIPEDIA, "Wikipédia", true, "Busca pública sem chave de API."),
                new FonteExternaRespostaDTO(WIKIDATA, "Wikidata", true, "Busca pública sem chave de API."),
                new FonteExternaRespostaDTO(GCD, "Grand Comics Database", true,
                        "Busca pública pela API oficial do comics.org, com limites de acesso."),
                new FonteExternaRespostaDTO(MARVEL, "Marvel API", marvelConfigurada(),
                        "Requer HQHUB_MARVEL_CHAVE_PUBLICA e HQHUB_MARVEL_CHAVE_PRIVADA."),
                new FonteExternaRespostaDTO(COMICVINE, "ComicVine API", comicVineConfigurada(),
                        "Requer HQHUB_COMICVINE_CHAVE_API."));
    }

    public RespostaBuscaExternaDTO buscar(String fonteExterna, String termo) {
        if (termo == null || termo.isBlank()) {
            throw new RegraNegocioException("Termo de busca é obrigatório.");
        }

        String fonteTratada = fonteExterna.toUpperCase();
        List<ResultadoBuscaExternaDTO> resultados = switch (fonteTratada) {
            case WIKIPEDIA -> buscarWikipedia(termo);
            case WIKIDATA -> buscarWikidata(termo);
            case GCD -> buscarGcd(termo);
            case MARVEL -> buscarMarvel(termo);
            case COMICVINE -> buscarComicVine(termo);
            default -> throw new RegraNegocioException("Fonte externa não suportada.");
        };

        return new RespostaBuscaExternaDTO(fonteTratada, termo, resultados);
    }

    public PaginaRespostaDTO<VolumeComicVineRespostaDTO> buscarVolumesComicVine(
            String termo,
            Integer pagina,
            Integer tamanho) {
        return buscarVolumesComicVine(termo, pagina, tamanho, null);
    }

    private PaginaRespostaDTO<VolumeComicVineRespostaDTO> buscarVolumesComicVine(
            String termo, Integer pagina, Integer tamanho, Integer anoInicio) {
        validarComicVineConfigurada();

        if (termo == null || termo.isBlank()) {
            throw new RegraNegocioException("Termo de busca é obrigatório.");
        }

        int paginaTratada = tratarPagina(pagina);
        int tamanhoTratado = tratarTamanhoComicVine(tamanho);
        int offset = paginaTratada * tamanhoTratado;

        String termoBusca = tituloSerieParaBuscaComicVine(termo);
        String filtro = "name:" + termoBusca + (anoInicio == null ? "" : ",start_year:" + anoInicio);
        String url = "https://comicvine.gamespot.com/api/volumes/?format=json"
                + "&limit=" + tamanhoTratado
                + "&offset=" + offset
                + "&sort=start_year:asc"
                + "&field_list=id,name,start_year,count_of_issues,publisher,site_detail_url,image,deck,description"
                + "&filter=" + codificar(filtro)
                + "&api_key=" + codificar(comicVineChaveApi.orElseThrow());
        JsonNode raiz = executarGet(url);
        List<VolumeComicVineRespostaDTO> itens = StreamSupport.stream(raiz.path("results").spliterator(), false)
                .map(this::montarVolumeComicVine)
                .toList();
        long totalItens = raiz.path("number_of_total_results").asLong(itens.size());

        return new PaginaRespostaDTO<>(itens, paginaTratada, tamanhoTratado, totalItens,
                calcularTotalPaginas(totalItens, tamanhoTratado));
    }

    public Optional<String> buscarCapaOriginalComicVine(String serie, String numero, String editora,
            Integer anoInicio, Integer anoEdicao, Optional<String> volumeConfirmado) {
        validarComicVineConfigurada();
        String numeroNormalizado = normalizarNumeroEdicao(numero);
        if (numeroNormalizado.isEmpty() || numeroNormalizado.contains(",") || numeroNormalizado.contains("|")) {
            return Optional.empty();
        }

        return volumeConfirmado.or(() -> buscarVolumeOriginalComicVine(serie, editora, anoInicio, anoEdicao))
                .flatMap(volume -> buscarCapaNoVolumeComicVine(volume, numeroNormalizado, anoEdicao));
    }

    private Optional<String> buscarVolumeOriginalComicVine(String serie, String editora, Integer anoInicio,
            Integer anoEdicao) {
        if (estaVazio(serie) || estaVazio(editora) || (anoInicio == null && anoEdicao == null)) {
            return Optional.empty();
        }

        String titulo = normalizarBuscaComicVine(tituloSerieParaBuscaComicVine(serie));
        String nomeEditora = normalizarBuscaComicVine(editora).replaceFirst(" comics$", "");
        var resposta = buscarVolumesComicVine(serie, 0, TAMANHO_MAXIMO_COMICVINE, anoInicio);
        if (resposta.totalItens() > resposta.itens().size()) {
            return Optional.empty();
        }
        var volumes = resposta.itens().stream()
                .filter(volume -> anoInicio != null ? anoInicio.equals(volume.anoInicio())
                        : volume.anoInicio() != null && volume.anoInicio() <= anoEdicao)
                .filter(volume -> titulo.equals(normalizarBuscaComicVine(tituloSerieParaBuscaComicVine(volume.titulo()))))
                .filter(volume -> nomeEditora.equals(normalizarBuscaComicVine(volume.editora()).replaceFirst(" comics$", "")))
                .map(VolumeComicVineRespostaDTO::idExterno)
                .filter(id -> id.matches("[0-9]+"))
                .distinct().toList();
        return volumes.size() == 1 ? Optional.of(volumes.get(0)) : Optional.empty();
    }

    private Optional<String> buscarCapaNoVolumeComicVine(String volume, String numero, Integer anoEdicao) {
        String numeroBusca = "1/2".equals(numero) ? "½" : numero;
        String url = "https://comicvine.gamespot.com/api/issues/?format=json&limit=2"
                + "&field_list=id,volume,issue_number,cover_date,store_date,image"
                + "&filter=" + codificar("volume:" + volume + ",issue_number:" + numeroBusca)
                + "&api_key=" + codificar(comicVineChaveApi.orElseThrow());
        JsonNode resposta = executarGet(url);
        JsonNode resultados = resposta.path("results");
        if (resposta.path("number_of_total_results").asInt() != 1 || resultados.size() != 1) {
            return Optional.empty();
        }

        var edicao = montarEdicaoComicVine(resultados.get(0), false);
        if (!volume.equals(edicao.idVolume()) || !numero.equals(normalizarNumeroEdicao(edicao.numero()))
                || !anoComicVineCompativel(anoEdicao, edicao)) {
            return Optional.empty();
        }
        return Optional.ofNullable(edicao.urlImagem()).filter(imagem -> !imagem.isBlank());
    }

    public Optional<EdicaoComicVineRespostaDTO> resolverEdicaoComicVineOriginal(
            String serie,
            String numero,
            Integer ano,
            String editora) {
        validarComicVineConfigurada();

        if (serie == null || serie.isBlank() || numero == null || numero.isBlank()) {
            return Optional.empty();
        }

        for (String termo : termosResolucaoComicVineOriginal(serie, numero, ano, editora)) {
            PaginaRespostaDTO<EdicaoComicVineRespostaDTO> resposta = buscarEdicoesComicVinePorTermo(termo, 0,
                    TAMANHO_MAXIMO_COMICVINE);
            List<EdicaoComicVineRespostaDTO> encontradas = resposta.itens().stream()
                    .filter(edicao -> edicaoComicVineOriginalCombina(serie, numero, ano, editora, edicao))
                    .filter(this::temIdentidadeComicVine)
                    .collect(java.util.stream.Collectors.toMap(
                            EdicaoComicVineRespostaDTO::idExterno,
                            edicao -> edicao,
                            (primeira, repetida) -> primeira,
                            LinkedHashMap::new))
                    .values().stream().toList();

            if (encontradas.size() == 1) {
                EdicaoComicVineRespostaDTO detalhe = buscarDetalheEdicaoComicVine(encontradas.get(0).idExterno());
                if (edicaoComicVineOriginalCombina(serie, numero, ano, editora, detalhe)) {
                    return Optional.of(detalhe);
                }
            }
        }

        return Optional.empty();
    }

    public PaginaRespostaDTO<EdicaoComicVineRespostaDTO> buscarEdicoesVolumeComicVine(
            String idVolume,
            Integer pagina,
            Integer tamanho) {
        return buscarEdicoesVolumeComicVine(idVolume, pagina, tamanho, null, null);
    }

    public PaginaRespostaDTO<EdicaoComicVineRespostaDTO> buscarEdicoesComicVinePorTermo(
            String termo,
            Integer pagina,
            Integer tamanho) {
        validarComicVineConfigurada();

        if (termo == null || termo.isBlank()) {
            throw new RegraNegocioException("Termo de busca é obrigatório.");
        }

        int paginaTratada = tratarPagina(pagina);
        int tamanhoTratado = tratarTamanhoComicVine(tamanho);
        int offset = paginaTratada * tamanhoTratado;

        String url = "https://comicvine.gamespot.com/api/search/?format=json"
                + "&limit=" + tamanhoTratado
                + "&offset=" + offset
                + "&resources=issue"
                + "&field_list=id,name,issue_number,cover_date,store_date,site_detail_url,image,deck,description,volume"
                + "&query=" + codificar(termo)
                + "&api_key=" + codificar(comicVineChaveApi.orElseThrow());
        JsonNode raiz = executarGet(url);

        List<EdicaoComicVineRespostaDTO> itens = StreamSupport.stream(raiz.path("results").spliterator(), false)
                .map(item -> montarEdicaoComicVine(item, false))
                .toList();
        long totalItens = raiz.path("number_of_total_results").asLong(itens.size());

        return new PaginaRespostaDTO<>(itens, paginaTratada, tamanhoTratado, totalItens,
                calcularTotalPaginas(totalItens, tamanhoTratado));
    }

    public EdicaoComicVineRespostaDTO resolverEdicaoComicVinePorSerieENumero(String serie, String numero) {
        validarComicVineConfigurada();

        if (serie == null || serie.isBlank() || numero == null || numero.isBlank()) {
            throw new RegraNegocioException("Série e número da edição são obrigatórios.");
        }

        for (String termo : termosResolucaoComicVine(serie, numero)) {
            PaginaRespostaDTO<EdicaoComicVineRespostaDTO> resposta = buscarEdicoesComicVinePorTermo(termo, 0,
                    TAMANHO_MAXIMO_COMICVINE);
            List<EdicaoComicVineRespostaDTO> encontradas = resposta.itens().stream()
                    .filter(edicao -> edicaoComicVineCombina(serie, numero, edicao))
                    .filter(this::temIdentidadeComicVine)
                    .collect(java.util.stream.Collectors.toMap(
                            EdicaoComicVineRespostaDTO::idExterno,
                            edicao -> edicao,
                            (primeira, repetida) -> primeira,
                            LinkedHashMap::new))
                    .values().stream().toList();

            if (encontradas.size() == 1) {
                EdicaoComicVineRespostaDTO detalhe = buscarDetalheEdicaoComicVine(encontradas.get(0).idExterno());
                if (edicaoComicVineCombina(serie, numero, detalhe) && !estaVazio(detalhe.urlImagem())) {
                    return detalhe;
                }
            }
        }

        throw new RegraNegocioException(
                "Edição não encontrada com correspondência única e capa na ComicVine para a série e número informados.");
    }

    private boolean temIdentidadeComicVine(EdicaoComicVineRespostaDTO edicao) {
        return edicao.idExterno() != null && !edicao.idExterno().isBlank();
    }

    private boolean estaVazio(String texto) {
        return texto == null || texto.isBlank();
    }

    public PaginaRespostaDTO<EdicaoComicVineRespostaDTO> buscarEdicoesVolumeComicVine(
            String idVolume,
            Integer pagina,
            Integer tamanho,
            String idPessoa,
            String papel) {
        validarComicVineConfigurada();

        if (idVolume == null || idVolume.isBlank()) {
            throw new RegraNegocioException("Identificador do volume é obrigatório.");
        }

        int paginaTratada = tratarPagina(pagina);
        int tamanhoTratado = tratarTamanhoComicVine(tamanho);

        if (temFiltroPessoaOuPapel(idPessoa, papel)) {
            return buscarEdicoesVolumeComicVineFiltradas(idVolume, paginaTratada, tamanhoTratado, idPessoa, papel);
        }

        int offset = paginaTratada * tamanhoTratado;

        String url = "https://comicvine.gamespot.com/api/issues/?format=json"
                + "&limit=" + tamanhoTratado
                + "&offset=" + offset
                + "&sort=cover_date:asc"
                + "&field_list=id,name,issue_number,cover_date,store_date,site_detail_url,image,deck,description,person_credits,character_credits,volume"
                + "&filter=" + codificar("volume:" + idVolume)
                + "&api_key=" + codificar(comicVineChaveApi.orElseThrow());
        JsonNode raiz = executarGet(url);
        List<EdicaoComicVineRespostaDTO> itens = StreamSupport.stream(raiz.path("results").spliterator(), false)
                .map(item -> montarEdicaoComicVine(item, false))
                .toList();
        long totalItens = raiz.path("number_of_total_results").asLong(itens.size());

        return new PaginaRespostaDTO<>(itens, paginaTratada, tamanhoTratado, totalItens,
                calcularTotalPaginas(totalItens, tamanhoTratado));
    }

    private PaginaRespostaDTO<EdicaoComicVineRespostaDTO> buscarEdicoesVolumeComicVineFiltradas(
            String idVolume,
            int pagina,
            int tamanho,
            String idPessoa,
            String papel) {
        int tamanhoConsulta = TAMANHO_MAXIMO_COMICVINE;
        int offset = 0;
        long totalVolume = 1;
        List<EdicaoComicVineRespostaDTO> filtradas = new ArrayList<>();

        while (offset < totalVolume && offset < LIMITE_EDICOES_FILTRO_CREDITOS) {
            String url = "https://comicvine.gamespot.com/api/issues/?format=json"
                    + "&limit=" + tamanhoConsulta
                    + "&offset=" + offset
                    + "&sort=cover_date:asc"
                    + "&field_list=id,name,aliases,issue_number,cover_date,store_date,site_detail_url,image,deck,description,person_credits,character_credits,volume"
                    + "&filter=" + codificar("volume:" + idVolume)
                    + "&api_key=" + codificar(comicVineChaveApi.orElseThrow());
            JsonNode raiz = executarGet(url);
            totalVolume = raiz.path("number_of_total_results").asLong(totalVolume);

            StreamSupport.stream(raiz.path("results").spliterator(), false)
                    .map(item -> buscarDetalheEdicaoParaFiltro(item.path("id").asText(null)))
                    .filter(Optional::isPresent)
                    .map(Optional::orElseThrow)
                    .filter(edicao -> creditoCombina(edicao.path("person_credits"), idPessoa, papel))
                    .map(item -> montarEdicaoComicVine(item, false))
                    .forEach(filtradas::add);

            offset += tamanhoConsulta;
        }

        long totalFiltrado = filtradas.size();
        int inicio = Math.min(pagina * tamanho, filtradas.size());
        int fim = Math.min(inicio + tamanho, filtradas.size());
        List<EdicaoComicVineRespostaDTO> itens = filtradas.subList(inicio, fim);

        return new PaginaRespostaDTO<>(itens, pagina, tamanho, totalFiltrado, calcularTotalPaginas(totalFiltrado, tamanho));
    }

    private Optional<JsonNode> buscarDetalheEdicaoParaFiltro(String idEdicao) {
        if (idEdicao == null || idEdicao.isBlank()) {
            return Optional.empty();
        }

        String url = "https://comicvine.gamespot.com/api/issue/4000-" + codificarCaminho(idEdicao) + "/?format=json"
                + "&field_list=id,name,aliases,issue_number,cover_date,store_date,site_detail_url,image,deck,description,person_credits,character_credits,volume"
                + "&api_key=" + codificar(comicVineChaveApi.orElseThrow());
        return Optional.of(executarGet(url).path("results"));
    }

    public EdicaoComicVineRespostaDTO buscarDetalheEdicaoComicVine(String idEdicao) {
        validarComicVineConfigurada();

        if (idEdicao == null || idEdicao.isBlank()) {
            throw new RegraNegocioException("Identificador da edição é obrigatório.");
        }

        String url = "https://comicvine.gamespot.com/api/issue/4000-" + codificarCaminho(idEdicao) + "/?format=json"
                + "&field_list=id,name,aliases,issue_number,cover_date,store_date,site_detail_url,image,deck,description,person_credits,character_credits,volume"
                + "&api_key=" + codificar(comicVineChaveApi.orElseThrow());
        JsonNode raiz = executarGet(url);
        JsonNode resultado = raiz.path("results");

        if (resultado.isMissingNode() || resultado.isNull()) {
            throw new RegraNegocioException("Edição não encontrada na ComicVine.");
        }

        return montarEdicaoComicVine(resultado, true);
    }

    public VolumeComicVineRespostaDTO buscarDetalheVolumeComicVine(String idVolume) {
        validarComicVineConfigurada();
        if (idVolume == null || idVolume.isBlank()) {
            throw new RegraNegocioException("Identificador do volume é obrigatório.");
        }
        String url = "https://comicvine.gamespot.com/api/volume/4050-" + codificarCaminho(idVolume)
                + "/?format=json"
                + "&field_list=id,name,start_year,count_of_issues,publisher,site_detail_url,image,deck,description"
                + "&api_key=" + codificar(comicVineChaveApi.orElseThrow());
        JsonNode resultado = executarGet(url).path("results");
        if (resultado.isMissingNode() || resultado.isNull()) {
            throw new RegraNegocioException("Volume não encontrado na ComicVine.");
        }
        return montarVolumeComicVine(resultado);
    }

    public PaginaRespostaDTO<PessoaComicVineRespostaDTO> buscarPessoasComicVine(
            String termo,
            Integer pagina,
            Integer tamanho) {
        validarComicVineConfigurada();

        if (termo == null || termo.isBlank()) {
            throw new RegraNegocioException("Termo de busca é obrigatório.");
        }

        int paginaTratada = tratarPagina(pagina);
        int tamanhoTratado = tratarTamanhoComicVine(tamanho);
        int offset = paginaTratada * tamanhoTratado;

        String url = "https://comicvine.gamespot.com/api/search/?format=json"
                + "&limit=" + tamanhoTratado
                + "&offset=" + offset
                + "&resources=person"
                + "&field_list=id,name,deck,description,birth,country,gender,site_detail_url,image,aliases"
                + "&query=" + codificar(termo)
                + "&api_key=" + codificar(comicVineChaveApi.orElseThrow());
        JsonNode raiz = executarGet(url);
        List<PessoaComicVineRespostaDTO> itens = StreamSupport.stream(raiz.path("results").spliterator(), false)
                .map(item -> montarPessoaComicVine(item, false))
                .toList();
        long totalItens = raiz.path("number_of_total_results").asLong(itens.size());

        return new PaginaRespostaDTO<>(itens, paginaTratada, tamanhoTratado, totalItens,
                calcularTotalPaginas(totalItens, tamanhoTratado));
    }

    public PessoaComicVineRespostaDTO buscarDetalhePessoaComicVine(String idPessoa) {
        validarComicVineConfigurada();

        if (idPessoa == null || idPessoa.isBlank()) {
            throw new RegraNegocioException("Identificador da pessoa é obrigatório.");
        }

        String url = "https://comicvine.gamespot.com/api/person/4040-" + codificarCaminho(idPessoa) + "/?format=json"
                + "&field_list=id,name,deck,description,birth,country,gender,site_detail_url,image,aliases"
                + "&api_key=" + codificar(comicVineChaveApi.orElseThrow());
        JsonNode raiz = executarGet(url);
        JsonNode resultado = raiz.path("results");

        if (resultado.isMissingNode() || resultado.isNull()) {
            throw new RegraNegocioException("Pessoa não encontrada na ComicVine.");
        }

        return montarPessoaComicVine(resultado, true);
    }

    private List<ResultadoBuscaExternaDTO> buscarWikipedia(String termo) {
        String url = "https://pt.wikipedia.org/w/api.php?action=query&list=search&format=json&utf8=1&srlimit=10&srsearch="
                + codificar(termo);
        JsonNode raiz = executarGet(url);

        return StreamSupport.stream(raiz.path("query").path("search").spliterator(), false)
                .map(this::montarResultadoWikipedia)
                .toList();
    }

    private ResultadoBuscaExternaDTO montarResultadoWikipedia(JsonNode item) {
        String id = item.path("pageid").asText();
        String titulo = item.path("title").asText();
        String descricao = limparHtml(item.path("snippet").asText());
        String url = "https://pt.wikipedia.org/?curid=" + id;

        return new ResultadoBuscaExternaDTO(WIKIPEDIA, id, "PAGINA", titulo, descricao, url, null);
    }

    private List<ResultadoBuscaExternaDTO> buscarWikidata(String termo) {
        String url = "https://www.wikidata.org/w/api.php?action=wbsearchentities&format=json&language=pt&limit=10&search="
                + codificar(termo);
        JsonNode raiz = executarGet(url);

        return StreamSupport.stream(raiz.path("search").spliterator(), false)
                .map(this::montarResultadoWikidata)
                .toList();
    }

    private ResultadoBuscaExternaDTO montarResultadoWikidata(JsonNode item) {
        String id = item.path("id").asText();
        String titulo = item.path("label").asText();
        String descricao = item.path("description").asText(null);
        String url = item.path("concepturi").asText("https://www.wikidata.org/wiki/" + id);

        return new ResultadoBuscaExternaDTO(WIKIDATA, id, "ENTIDADE", titulo, descricao, url, null);
    }

    private List<ResultadoBuscaExternaDTO> buscarGcd(String termo) {
        String url = "https://www.comics.org/api/series/name/" + codificarCaminho(termo) + "/";
        JsonNode raiz = executarGet(url);
        JsonNode resultados = raiz.has("results") ? raiz.path("results") : raiz;

        return StreamSupport.stream(resultados.spliterator(), false)
                .map(this::montarResultadoGcd)
                .toList();
    }

    private ResultadoBuscaExternaDTO montarResultadoGcd(JsonNode item) {
        String id = item.path("id").asText();
        String titulo = item.path("name").asText(item.path("title").asText());
        String anoInicio = item.path("year_began").asText(null);
        String anoFim = item.path("year_ended").asText(null);
        String descricao = "Série no Grand Comics Database"
                + (anoInicio == null ? "" : ", início: " + anoInicio)
                + (anoFim == null ? "" : ", fim: " + anoFim);
        String url = item.path("url").asText(null);

        if (url == null && !id.isBlank()) {
            url = "https://www.comics.org/series/" + id + "/";
        }

        return new ResultadoBuscaExternaDTO(GCD, id, "SERIE", titulo, descricao, url, null);
    }

    private List<ResultadoBuscaExternaDTO> buscarMarvel(String termo) {
        if (!marvelConfigurada()) {
            throw new RegraNegocioException("Marvel API não configurada. Informe as variáveis HQHUB_MARVEL_CHAVE_PUBLICA e HQHUB_MARVEL_CHAVE_PRIVADA.");
        }

        String timestamp = String.valueOf(Instant.now().toEpochMilli());
        String hash = gerarHashMarvel(timestamp);
        String url = "https://gateway.marvel.com/v1/public/comics?limit=10&titleStartsWith=" + codificar(termo)
                + "&ts=" + timestamp
                + "&apikey=" + codificar(marvelChavePublica.orElseThrow())
                + "&hash=" + hash;
        JsonNode raiz = executarGet(url);

        return StreamSupport.stream(raiz.path("data").path("results").spliterator(), false)
                .map(this::montarResultadoMarvel)
                .toList();
    }

    private ResultadoBuscaExternaDTO montarResultadoMarvel(JsonNode item) {
        String id = item.path("id").asText();
        String titulo = item.path("title").asText();
        String descricao = item.path("description").asText(null);
        String url = extrairPrimeiraUrl(item.path("urls"));
        String imagem = null;

        if (item.has("thumbnail")) {
            imagem = item.path("thumbnail").path("path").asText() + "." + item.path("thumbnail").path("extension").asText();
        }

        return new ResultadoBuscaExternaDTO(MARVEL, id, "EDICAO", titulo, descricao, url, imagem);
    }

    private List<ResultadoBuscaExternaDTO> buscarComicVine(String termo) {
        validarComicVineConfigurada();

        String url = "https://comicvine.gamespot.com/api/search/?format=json&limit=10&resources=issue,volume&query="
                + codificar(termo)
                + "&api_key=" + codificar(comicVineChaveApi.orElseThrow());
        JsonNode raiz = executarGet(url);

        return StreamSupport.stream(raiz.path("results").spliterator(), false)
                .map(this::montarResultadoComicVine)
                .toList();
    }

    private ResultadoBuscaExternaDTO montarResultadoComicVine(JsonNode item) {
        String id = item.path("id").asText();
        String titulo = item.path("name").asText();
        String descricao = limparHtml(item.path("deck").asText(null));
        String url = item.path("site_detail_url").asText(null);
        String imagem = item.path("image").path("original_url").asText(null);
        String tipo = item.path("resource_type").asText("RESULTADO").toUpperCase();

        return new ResultadoBuscaExternaDTO(COMICVINE, id, tipo, titulo, descricao, url, imagem);
    }

    private VolumeComicVineRespostaDTO montarVolumeComicVine(JsonNode item) {
        String id = item.path("id").asText();
        String titulo = item.path("name").asText();
        String editora = item.path("publisher").path("name").asText(null);
        Integer anoInicio = inteiroOuNulo(item.path("start_year"));
        Integer quantidadeEdicoes = inteiroOuNulo(item.path("count_of_issues"));
        String descricao = descricaoExibicao(null, limparHtml(item.path("deck").asText(item.path("description").asText(null))), false);
        String url = item.path("site_detail_url").asText(null);
        String imagem = item.path("image").path("original_url").asText(null);

        return new VolumeComicVineRespostaDTO(id, titulo, editora, anoInicio, quantidadeEdicoes, descricao, url, imagem);
    }

    private EdicaoComicVineRespostaDTO montarEdicaoComicVine(JsonNode item, boolean traduzirDescricao) {
        String id = item.path("id").asText();
        String numero = item.path("issue_number").asText(null);
        String titulo = item.path("name").asText(null);
        JsonNode volume = item.path("volume");
        String nomeVolume = volume.path("name").asText(null);
        String editora = volume.path("publisher").path("name").asText(null);
        String idVolume = volume.path("id").asText(null);
        String dataCapa = item.path("cover_date").asText(null);
        String dataVenda = item.path("store_date").asText(null);
        String descricaoOriginal = limparHtml(item.path("description").asText(item.path("deck").asText(null)));
        String descricao = descricaoExibicao(null, descricaoOriginal, traduzirDescricao);
        String url = item.path("site_detail_url").asText(null);
        String imagem = item.path("image").path("original_url").asText(null);
        List<CreditoComicVineRespostaDTO> creditos = StreamSupport.stream(item.path("person_credits").spliterator(), false)
                .map(this::montarCreditoComicVine)
                .toList();
        List<String> personagens = StreamSupport.stream(item.path("character_credits").spliterator(), false)
                .map(personagem -> personagem.path("name").asText())
                .filter(nome -> !nome.isBlank())
                .toList();
        List<String> conteudos = montarConteudosComicVine(titulo, item.path("aliases").asText(null));

        return new EdicaoComicVineRespostaDTO(id, numero, titulo, nomeVolume, editora, idVolume, dataCapa, dataVenda,
                descricao, descricaoOriginal, null, descricao, url, imagem, creditos, personagens, conteudos);
    }

    private CreditoComicVineRespostaDTO montarCreditoComicVine(JsonNode item) {
        String id = item.path("id").asText(null);
        String nome = item.path("name").asText(null);
        String papel = traduzirPapelCredito(item.path("role").asText(null));
        String url = item.path("site_detail_url").asText(null);

        return new CreditoComicVineRespostaDTO(id, nome, papel, url);
    }

    private PessoaComicVineRespostaDTO montarPessoaComicVine(JsonNode item, boolean traduzirDescricao) {
        String descricaoOriginal = limparHtml(item.path("description").asText(item.path("deck").asText(null)));

        return new PessoaComicVineRespostaDTO(
                item.path("id").asText(null),
                item.path("name").asText(null),
                descricaoExibicao(null, descricaoOriginal, traduzirDescricao),
                descricaoOriginal,
                item.path("birth").asText(null),
                item.path("country").asText(null),
                generoPessoa(item.path("gender").asText(null)),
                item.path("aliases").asText(null),
                item.path("site_detail_url").asText(null),
                item.path("image").path("original_url").asText(null));
    }

    private boolean creditoCombina(JsonNode creditos, String idPessoa, String papel) {
        if (!creditos.isArray()) {
            return false;
        }

        return StreamSupport.stream(creditos.spliterator(), false)
                .anyMatch(credito -> pessoaCombina(credito, idPessoa) && papelCombina(credito, papel));
    }

    private boolean pessoaCombina(JsonNode credito, String idPessoa) {
        if (idPessoa == null || idPessoa.isBlank()) {
            return true;
        }

        return idPessoa.equals(credito.path("id").asText(null));
    }

    private boolean papelCombina(JsonNode credito, String papel) {
        if (papel == null || papel.isBlank()) {
            return true;
        }

        return credito.path("role").asText("").toLowerCase().contains(papel.toLowerCase());
    }

    private boolean temFiltroPessoaOuPapel(String idPessoa, String papel) {
        return (idPessoa != null && !idPessoa.isBlank()) || (papel != null && !papel.isBlank());
    }

    private String generoPessoa(String genero) {
        if ("1".equals(genero)) {
            return "Masculino";
        }

        if ("2".equals(genero)) {
            return "Feminino";
        }

        return genero == null || genero.isBlank() ? null : genero;
    }

    private JsonNode executarGet(String url) {
        try {
            URI uri = URI.create(url);
            boolean comicVine = "comicvine.gamespot.com".equalsIgnoreCase(uri.getHost());
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(uri)
                    .timeout(TEMPO_LIMITE_REQUISICAO)
                    .header("Accept", "application/json")
                    .header("User-Agent", "Coleciona HQ/1.0")
                    .GET()
                    .build();

            int maximoTentativas = comicVine ? 3 : 1;
            for (int tentativa = 1; tentativa <= maximoTentativas; tentativa++) {
                if (comicVine) {
                    aguardarIntervaloComicVine();
                }
                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

                if ((response.statusCode() == 420 || response.statusCode() == 429)
                        && tentativa < maximoTentativas) {
                    Thread.sleep(esperaBloqueioComicVine(response, tentativa));
                    continue;
                }
                if (response.statusCode() == 420 || response.statusCode() == 429) {
                    throw new RegraNegocioException(
                            "A Comic Vine limitou temporariamente as consultas. Aguarde alguns minutos e tente novamente.");
                }
                if (response.statusCode() < 200 || response.statusCode() >= 300) {
                    throw new RegraNegocioException("Falha ao consultar API externa. Status: " + response.statusCode());
                }
                return objectMapper.readTree(response.body());
            }
            throw new RegraNegocioException("A Comic Vine não respondeu após novas tentativas.");
        } catch (IOException e) {
            throw new RegraNegocioException("Falha ao consultar API externa. Verifique sua conexão, chave de API e tente novamente.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RegraNegocioException("Consulta à API externa foi interrompida.");
        }
    }

    private void aguardarIntervaloComicVine() throws InterruptedException {
        synchronized (LIMITE_COMICVINE) {
            long agora = System.currentTimeMillis();
            long espera = Math.max(0L, proximaConsultaComicVine - agora);
            if (espera > 0L) {
                Thread.sleep(espera);
            }
            proximaConsultaComicVine = System.currentTimeMillis() + INTERVALO_COMICVINE_MILIS;
        }
    }

    private long esperaBloqueioComicVine(HttpResponse<?> response, int tentativa) {
        return response.headers().firstValue("Retry-After")
                .map(valor -> {
                    try {
                        return Math.max(1L, Long.parseLong(valor.trim())) * 1_000L;
                    } catch (NumberFormatException ignorada) {
                        return 5_000L * tentativa;
                    }
                })
                .orElse(5_000L * tentativa);
    }

    private String extrairPrimeiraUrl(JsonNode urls) {
        if (!urls.isArray() || urls.isEmpty()) {
            return null;
        }

        return urls.get(0).path("url").asText(null);
    }

    private String limparHtml(String texto) {
        if (texto == null) {
            return null;
        }

        return texto.replaceAll("<[^>]*>", "")
                .replace("&quot;", "\"")
                .replace("&amp;", "&")
                .replace("&nbsp;", " ")
                .trim();
    }

    private List<String> montarConteudosComicVine(String titulo, String aliases) {
        Set<String> conteudos = new LinkedHashSet<>();

        adicionarConteudosSeparados(conteudos, aliases);

        if (conteudos.isEmpty()) {
            adicionarConteudosSeparados(conteudos, titulo);
        }

        return new ArrayList<>(conteudos);
    }

    private void adicionarConteudosSeparados(Set<String> conteudos, String texto) {
        if (texto == null || texto.isBlank()) {
            return;
        }

        for (String parte : texto.split("\\r?\\n|;")) {
            String tratado = parte.trim();
            if (!tratado.isBlank()) {
                conteudos.add(tratado);
            }
        }
    }

    private String descricaoExibicao(String descricaoPortugues, String descricaoOriginal, boolean traduzirDescricao) {
        if (descricaoPortugues != null && !descricaoPortugues.isBlank()) {
            return descricaoPortugues;
        }

        if (descricaoOriginal != null && !descricaoOriginal.isBlank()) {
            if (!pareceTextoIngles(descricaoOriginal)) {
                return descricaoOriginal;
            }

            if (traduzirDescricao) {
                return traduzirDescricaoParaPortugues(descricaoOriginal);
            }

            return "Sinopse importada da ComicVine. Abra os detalhes para ver a descrição em português quando a tradução estiver disponível.";
        }

        return "Descrição não disponível.";
    }

    private String traduzirDescricaoParaPortugues(String descricaoOriginal) {
        return traducoesDescricao.computeIfAbsent(descricaoOriginal, texto -> {
            try {
                String textoLimitado = texto.length() > LIMITE_TRADUCAO_DESCRICAO
                        ? texto.substring(0, LIMITE_TRADUCAO_DESCRICAO)
                        : texto;
                String url = "https://api.mymemory.translated.net/get?q=" + codificar(textoLimitado)
                        + "&langpair=en|pt-BR";
                JsonNode raiz = executarGet(url);
                String traducao = limparHtml(raiz.path("responseData").path("translatedText").asText(null));

                if (traducao != null && !traducao.isBlank() && !traducao.equalsIgnoreCase(textoLimitado)) {
                    return traducao;
                }
            } catch (RuntimeException e) {
                // A tradução externa é só uma melhoria de apresentação; a busca não deve falhar por isso.
            }

            return "A ComicVine fornece esta sinopse em inglês. Tradução automática indisponível no momento.";
        });
    }

    private boolean pareceTextoIngles(String texto) {
        String tratado = " " + texto.toLowerCase() + " ";
        return tratado.contains(" the ")
                || tratado.contains(" and ")
                || tratado.contains(" with ")
                || tratado.contains(" from ")
                || tratado.contains(" is ")
                || tratado.contains(" are ")
                || tratado.contains(" writer ")
                || tratado.contains(" artist ");
    }

    private String traduzirPapelCredito(String papel) {
        if (papel == null || papel.isBlank()) {
            return papel;
        }

        String normalizado = papel.toLowerCase();
        return normalizado
                .replace("writer", "roteirista")
                .replace("artist", "desenhista")
                .replace("penciller", "desenhista")
                .replace("inker", "arte-finalista")
                .replace("colorist", "colorista")
                .replace("letterer", "letrista")
                .replace("editor", "editor")
                .replace("cover", "capa")
                .replace("creator", "criador");
    }

    private String descricaoExibicao(String descricaoPortugues, String descricaoOriginal) {
        if (descricaoPortugues != null && !descricaoPortugues.isBlank()) {
            return descricaoPortugues;
        }

        if (descricaoOriginal != null && !descricaoOriginal.isBlank()) {
            return descricaoOriginal;
        }

        return "Descrição não disponível.";
    }

    private Integer inteiroOuNulo(JsonNode valor) {
        if (valor == null || valor.isMissingNode() || valor.isNull() || valor.asText().isBlank()) {
            return null;
        }

        return valor.asInt();
    }

    private int tratarPagina(Integer pagina) {
        if (pagina == null || pagina < 0) {
            return 0;
        }

        return pagina;
    }

    private int tratarTamanhoComicVine(Integer tamanho) {
        if (tamanho == null || tamanho <= 0) {
            return TAMANHO_PADRAO_COMICVINE;
        }

        return Math.min(tamanho, TAMANHO_MAXIMO_COMICVINE);
    }

    private Set<String> termosResolucaoComicVine(String serie, String numero) {
        Set<String> termos = new LinkedHashSet<>();
        String serieLimpa = tituloSerieParaBuscaComicVine(serie);
        String numeroLimpo = numero.trim();

        Set<String> numerosBusca = new LinkedHashSet<>();
        numerosBusca.add(numeroLimpo);
        if (normalizarNumeroEdicao(numeroLimpo).equals("1/2")) {
            numerosBusca.add("½");
            numerosBusca.add("0.5");
        }
        for (String numeroBusca : numerosBusca) {
            adicionarTermoResolucao(termos, serieLimpa, numeroBusca);
            adicionarTermoResolucao(termos, inverterArtigoFinal(serieLimpa), numeroBusca);
            adicionarTermoResolucao(termos, removerArtigos(serieLimpa), numeroBusca);
            adicionarTermoResolucao(termos, serie, numeroBusca);
        }

        return termos;
    }

    private Set<String> termosResolucaoComicVineOriginal(String serie, String numero, Integer ano, String editora) {
        Set<String> termos = new LinkedHashSet<>();
        for (String termo : termosResolucaoComicVine(serie, numero)) {
            termos.add(termo);
            if (ano != null) {
                termos.add((termo + " " + ano).trim());
            }
            if (editora != null && !editora.isBlank()) {
                termos.add((termo + " " + editora.trim()).trim());
            }
        }
        return termos;
    }

    private void adicionarTermoResolucao(Set<String> termos, String serie, String numero) {
        if (serie != null && !serie.isBlank() && numero != null && !numero.isBlank()) {
            termos.add((serie.trim() + " " + numero.trim()).trim());
        }
    }

    private boolean edicaoComicVineCombina(String serie, String numero, EdicaoComicVineRespostaDTO edicao) {
        if (!normalizarNumeroEdicao(numero).equals(normalizarNumeroEdicao(edicao.numero()))) {
            return false;
        }

        List<String> tokensSerie = tokensBuscaComicVine(serie);
        String textoResultado = normalizarBuscaComicVine(
                (edicao.nomeVolume() == null ? "" : edicao.nomeVolume()) + " "
                        + (edicao.titulo() == null ? "" : edicao.titulo()));
        return tokensSerie.isEmpty() || tokensSerie.stream().allMatch(textoResultado::contains);
    }

    private boolean edicaoComicVineOriginalCombina(
            String serie,
            String numero,
            Integer ano,
            String editora,
            EdicaoComicVineRespostaDTO edicao) {
        return edicaoComicVineCombina(serie, numero, edicao)
                && anoComicVineCompativel(ano, edicao)
                && editoraComicVineCompativel(editora, edicao)
                && edicao.idExterno() != null
                && !edicao.idExterno().isBlank();
    }

    private boolean anoComicVineCompativel(Integer ano, EdicaoComicVineRespostaDTO edicao) {
        if (ano == null) {
            return true;
        }

        return ano.equals(anoDataComicVine(edicao.dataCapa()))
                || ano.equals(anoDataComicVine(edicao.dataVenda()));
    }

    private Integer anoDataComicVine(String data) {
        if (data == null || data.isBlank()) {
            return null;
        }

        try {
            return LocalDate.parse(data).getYear();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private boolean editoraComicVineCompativel(String editora, EdicaoComicVineRespostaDTO edicao) {
        if (editora == null || editora.isBlank() || edicao.editora() == null || edicao.editora().isBlank()) {
            return true;
        }

        List<String> tokensEditora = tokensBuscaComicVine(editora);
        String editoraResultado = normalizarBuscaComicVine(edicao.editora());
        return tokensEditora.isEmpty() || tokensEditora.stream().allMatch(editoraResultado::contains);
    }

    private String tituloSerieParaBuscaComicVine(String titulo) {
        if (titulo == null) {
            return "";
        }

        return titulo.replaceAll("\\(\\d{4}\\)", " ")
                .replaceFirst("(?i)^liga\\s+da\\s+justi[cç]a\\s+da\\s+america\\b", "Justice League of America")
                .replaceAll("(?i),\\s*the\\b", " ")
                .replaceAll("(?i)\\bthe\\b", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private String inverterArtigoFinal(String titulo) {
        if (titulo == null || titulo.isBlank()) {
            return "";
        }

        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("(?i)^(.+),\\s*the\\b.*$").matcher(titulo);
        if (matcher.find()) {
            return "The " + matcher.group(1).trim();
        }

        return "The " + titulo.trim();
    }

    private String removerArtigos(String titulo) {
        if (titulo == null) {
            return "";
        }

        return titulo.replaceAll("(?i)\\bthe\\b", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private List<String> tokensBuscaComicVine(String texto) {
        return List.of(normalizarBuscaComicVine(tituloSerieParaBuscaComicVine(texto)).split(" "))
                .stream()
                .filter(token -> token.length() > 2)
                .toList();
    }

    private String normalizarNumeroEdicao(String numero) {
        if (numero == null) {
            return "";
        }
        String normalizado = numero.toLowerCase(Locale.ROOT).replaceFirst("^#", "").trim();
        return normalizado.matches("^(?:½|1\\s*/\\s*2|0[.,]5)$") ? "1/2" : normalizado;
    }

    private String normalizarBuscaComicVine(String texto) {
        if (texto == null) {
            return "";
        }

        String normalizado = java.text.Normalizer.normalize(texto, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return normalizado.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private int calcularTotalPaginas(long totalItens, int tamanho) {
        if (totalItens == 0) {
            return 0;
        }

        return (int) Math.ceil((double) totalItens / tamanho);
    }

    private String codificar(String valor) {
        return URLEncoder.encode(valor, StandardCharsets.UTF_8);
    }

    private String codificarCaminho(String valor) {
        return codificar(valor).replace("+", "%20");
    }

    private boolean marvelConfigurada() {
        return marvelChavePublica.filter(chave -> !chave.isBlank()).isPresent()
                && marvelChavePrivada.filter(chave -> !chave.isBlank()).isPresent();
    }

    private boolean comicVineConfigurada() {
        return comicVineChaveApi.filter(chave -> !chave.isBlank()).isPresent();
    }

    private void validarComicVineConfigurada() {
        if (!comicVineConfigurada()) {
            throw new RegraNegocioException("ComicVine API não configurada. Informe a variável HQHUB_COMICVINE_CHAVE_API.");
        }
    }

    private String gerarHashMarvel(String timestamp) {
        try {
            String base = timestamp + marvelChavePrivada.orElseThrow() + marvelChavePublica.orElseThrow();
            MessageDigest digest = MessageDigest.getInstance("MD5");
            return HexFormat.of().formatHex(digest.digest(base.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new RegraNegocioException("Não foi possível gerar autenticação da Marvel API.");
        }
    }
}
