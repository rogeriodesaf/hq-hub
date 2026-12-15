package br.com.hqhub.repository;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.Comparator;

import br.com.hqhub.entity.Edicao;
import br.com.hqhub.entity.Serie;
import br.com.hqhub.entity.TipoSerie;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import io.quarkus.panache.common.Page;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;

@ApplicationScoped
public class EdicaoRepository implements PanacheRepository<Edicao> {

    private static final Set<String> STOPWORDS = Set.of(
            "a", "o", "os", "as",
            "de", "da", "do", "das", "dos",
            "e", "em", "na", "no", "nas", "nos",
            "para", "por", "com", "sem", "ao", "aos");

    private static final String ACENTOS = "áàâãäéèêëíìîïóòôõöúùûüçÁÀÂÃÄÉÈÊËÍÌÎÏÓÒÔÕÖÚÙÛÜÇ";
    private static final String SEM_ACENTOS = "aaaaaeeeeiiiiooooouuuucAAAAAEEEEIIIIOOOOOUUUUC";

    private final EntityManager entityManager;

    public EdicaoRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    public List<Long> listarIdsParaSitemap() {
        return entityManager.createQuery("select e.id from Edicao e order by e.id", Long.class)
                .getResultList();
    }

    public boolean existePorNumeroESerie(String numero, Long serieId) {
        return buscarPorNumeroESerie(numero, serieId).isPresent();
    }

    public long contarPorSerie(Long serieId) {
        return count("serie.id", serieId);
    }

    public Optional<String> primeiraCapaPorSerie(Long serieId) {
        return entityManager.createQuery("""
                select edicao.urlCapa
                  from Edicao edicao
                 where edicao.serie.id = :serieId
                   and edicao.urlCapa is not null
                   and edicao.urlCapa <> ''
                   and lower(edicao.urlCapa) not like '%guiadosquadrinhos.com%'
                 order by edicao.id
                """, String.class)
                .setParameter("serieId", serieId)
                .setMaxResults(1)
                .getResultStream()
                .findFirst();
    }

    public Optional<String> capaPublicaPorEdicao(Long edicaoId) {
        return entityManager.createQuery("""
                select edicao.urlCapa
                  from Edicao edicao
                 where edicao.id = :edicaoId
                   and edicao.urlCapa is not null
                   and edicao.urlCapa <> ''
                   and lower(edicao.urlCapa) not like '%guiadosquadrinhos.com%'
                """, String.class)
                .setParameter("edicaoId", edicaoId)
                .getResultStream()
                .findFirst();
    }

    public Optional<Edicao> primeiraEdicaoPorSerie(Long serieId) {
        return find("serie.id = ?1 order by id", serieId).firstResultOptional();
    }

    public Optional<Edicao> buscarOriginalParaCapa(Long edicaoId) {
        return find("""
                select edicao
                  from Edicao edicao
                  join fetch edicao.serie serie
                  join fetch serie.editora
                 where edicao.id = ?1
                   and serie.tipoSerie = ?2
                """, edicaoId, TipoSerie.ESTRANGEIRA).firstResultOptional();
    }

    public boolean existePorNumeroESerieEmOutraEdicao(String numero, Long serieId, Long id) {
        return buscarPorNumeroESerie(numero, serieId)
                .filter(edicao -> !edicao.getId().equals(id))
                .isPresent();
    }

    public Optional<Edicao> buscarPorNumeroESerie(String numero, Long serieId) {
        if (numero == null || serieId == null) {
            return Optional.empty();
        }

        String numeroNormalizado = normalizarCompacto(numero);
        return find("serie.id = ?1", serieId)
                .stream()
                .filter(edicao -> normalizarCompacto(edicao.getNumero()).equals(numeroNormalizado))
                .findFirst();
    }

    public List<Edicao> buscarPorIdentidadeSerieEstrangeira(String tituloSerie, Integer anoSerie) {
        if (tituloSerie == null || tituloSerie.isBlank()) {
            return List.of();
        }
        String filtroAno = anoSerie == null ? "" : " and s.ano_inicio = :anoSerie";
        var query = entityManager.createNativeQuery("""
                select ed.*
                  from edicoes ed
                  join series s on s.id = ed.serie_id
                 where s.tipo_serie = :tipoSerie
                   and hqhub_normalizar_titulo_serie(s.titulo)
                       = hqhub_normalizar_titulo_serie(:tituloSerie)
                """ + filtroAno + " order by ed.id", Edicao.class)
                .setParameter("tipoSerie", TipoSerie.ESTRANGEIRA.name())
                .setParameter("tituloSerie", tituloSerie.trim());
        if (anoSerie != null) {
            query.setParameter("anoSerie", anoSerie);
        }
        return query.getResultStream()
                .map(Edicao.class::cast)
                .toList();
    }

    public boolean existePorOrigemExterna(String fonteExterna, String idExterno) {
        if (fonteExterna == null || idExterno == null) {
            return false;
        }

        return find("fonteExterna = ?1 and idExterno = ?2", fonteExterna, idExterno)
                .firstResultOptional()
                .isPresent();
    }

    public Optional<Edicao> buscarPorOrigemExterna(String fonteExterna, String idExterno) {
        if (fonteExterna == null || idExterno == null) {
            return Optional.empty();
        }

        if ("COMICVINE".equals(fonteExterna)) {
            return buscarCorrespondenteComicVine(idExterno, null, null);
        }
        return find("fonteExterna = ?1 and idExterno = ?2", fonteExterna, idExterno)
                .firstResultOptional();
    }

    public Optional<Edicao> buscarCorrespondenteComicVine(String idEdicao, String idVolume, String numero) {
        if (idEdicao == null && (idVolume == null || numero == null)) return Optional.empty();
        // Fallback apenas para identidades editoriais previamente verificadas na migração.
        // O ano da publicação da edição não é o ano de início da coleção.
        return entityManager.createNativeQuery("""
                select e.* from edicoes e join series s on s.id = e.serie_id
                where e.id_comic_vine in (:idEdicao, :idCanonico)
                   or (e.fonte_externa = 'COMICVINE' and e.id_externo in (:idEdicao, :idCanonico))
                   or (hqhub_normalizar_identidade(e.numero) = hqhub_normalizar_identidade(:numero)
                       and exists (
                           select 1 from correspondencias_series_externas c
                           join editoras editora on editora.id = s.editora_id
                           where c.fonte_externa = 'COMICVINE' and c.id_volume = :idVolume
                             and s.tipo_serie = 'ESTRANGEIRA'
                             and hqhub_normalizar_titulo_serie(s.titulo) = hqhub_normalizar_titulo_serie(c.titulo_catalogo)
                             and hqhub_normalizar_titulo_serie(editora.nome) = hqhub_normalizar_titulo_serie(c.editora)
                             and s.ano_inicio = c.ano_inicio))
                order by (select count(*) from publicacoes_historias p
                          where p.edicao_original_id = e.id) desc, e.id
                """, Edicao.class)
                .setParameter("idEdicao", idEdicao == null ? "" : idEdicao.replaceFirst("^4000-", ""))
                .setParameter("idCanonico", idEdicao == null ? "" : "4000-" + idEdicao.replaceFirst("^4000-", ""))
                .setParameter("idVolume", idVolume == null ? "" : idVolume.replaceFirst("^4050-", ""))
                .setParameter("numero", numero == null ? "" : numero)
                .setMaxResults(1).getResultStream().map(Edicao.class::cast).findFirst();
    }

    public Edicao resolverOriginalComVinculos(Edicao original) {
        var serie = original.getSerie();
        if (serie.getTipoSerie() != TipoSerie.ESTRANGEIRA) return original;
        return buscarVolumeComicVineConfirmado(serie)
                .flatMap(id -> buscarCorrespondenteComicVine(null, id, original.getNumero())).orElse(original);
    }

    public Optional<String> buscarVolumeComicVineConfirmado(Serie serie) {
        List<?> volumes = entityManager.createNativeQuery("""
                select distinct id_volume from correspondencias_series_externas
                 where fonte_externa = 'COMICVINE'
                   and hqhub_normalizar_titulo_serie(titulo_catalogo) = hqhub_normalizar_titulo_serie(:titulo)
                   and hqhub_normalizar_titulo_serie(editora) = hqhub_normalizar_titulo_serie(:editora)
                   and ano_inicio = :ano
                """)
                .setParameter("titulo", serie.getTitulo())
                .setParameter("editora", serie.getEditora().getNome())
                .setParameter("ano", serie.getAnoInicio() == null ? -1 : serie.getAnoInicio())
                .setMaxResults(2).getResultList();
        return volumes.size() == 1 ? Optional.of(volumes.get(0).toString()) : Optional.empty();
    }

    public List<Long> listarIdsOriginaisCorrespondentes(Edicao original) {
        var serie = original.getSerie();
        if (serie.getTipoSerie() != TipoSerie.ESTRANGEIRA) return List.of(original.getId());
        var ids = entityManager.createNativeQuery("""
                select distinct e.id from edicoes e join series s on s.id = e.serie_id
                join editoras editora on editora.id = s.editora_id
                join correspondencias_series_externas c
                  on c.fonte_externa = 'COMICVINE'
                 and hqhub_normalizar_titulo_serie(c.titulo_catalogo) = hqhub_normalizar_titulo_serie(s.titulo)
                 and hqhub_normalizar_titulo_serie(c.editora) = hqhub_normalizar_titulo_serie(editora.nome)
                 and c.ano_inicio = s.ano_inicio
                where s.tipo_serie = 'ESTRANGEIRA'
                  and hqhub_normalizar_identidade(e.numero) = hqhub_normalizar_identidade(:numero)
                  and c.id_volume in (
                      select id_volume from correspondencias_series_externas
                       where fonte_externa = 'COMICVINE'
                         and hqhub_normalizar_titulo_serie(titulo_catalogo) = hqhub_normalizar_titulo_serie(:titulo)
                         and hqhub_normalizar_titulo_serie(editora) = hqhub_normalizar_titulo_serie(:editora)
                         and ano_inicio = :ano)
                """)
                .setParameter("numero", original.getNumero()).setParameter("titulo", serie.getTitulo())
                .setParameter("editora", serie.getEditora().getNome())
                .setParameter("ano", serie.getAnoInicio() == null ? -1 : serie.getAnoInicio())
                .getResultStream().map(id -> ((Number) id).longValue()).toList();
        return ids.isEmpty() ? List.of(original.getId()) : ids;
    }

    public List<Edicao> listarCandidatasCapaComicVine(
            String fonteExterna,
            int limite,
            String serie,
            String numero,
            Long serieBrasileiraId,
            Long aposId) {
        StringBuilder sql = new StringBuilder("""
                select distinct e.*
                from edicoes e
                left join publicacoes_historias p on p.edicao_original_id = e.id
                inner join series s on s.id = e.serie_id
                left join edicoes eb on eb.id = p.edicao_publicada_id
                where (e.url_capa is null or trim(e.url_capa) = '')
                """);

        if (serieBrasileiraId != null) {
            sql.append(" and (e.serie_id = :serieBrasileiraId or eb.serie_id = :serieBrasileiraId)");
        } else {
            sql.append(" and e.fonte_externa = :fonteExterna and p.id is not null");
        }

        if (serie != null && !serie.isBlank()) {
            sql.append(" and lower(s.titulo) like :serie");
        }

        if (numero != null && !numero.isBlank()) {
            sql.append(" and lower(e.numero) = :numero");
        }

        if (aposId != null && aposId > 0) {
            sql.append(" and e.id > :aposId");
        }

        sql.append(" order by e.id");

        var query = entityManager.createNativeQuery(sql.toString(), Edicao.class)
                .setMaxResults(limite);

        if (serieBrasileiraId != null) {
            query.setParameter("serieBrasileiraId", serieBrasileiraId);
        } else {
            query.setParameter("fonteExterna", fonteExterna);
        }

        if (serie != null && !serie.isBlank()) {
            query.setParameter("serie", "%" + serie.trim().toLowerCase() + "%");
        }

        if (numero != null && !numero.isBlank()) {
            query.setParameter("numero", numero.trim().toLowerCase());
        }

        if (aposId != null && aposId > 0) {
            query.setParameter("aposId", aposId);
        }

        return query.getResultList();
    }

    public boolean existePorOrigemExternaEmOutraEdicao(String fonteExterna, String idExterno, Long id) {
        if (fonteExterna == null || idExterno == null) {
            return false;
        }

        return find("fonteExterna = ?1 and idExterno = ?2 and id <> ?3", fonteExterna, idExterno, id)
                .firstResultOptional()
                .isPresent();
    }

    public List<Edicao> buscarPaginado(Long serieId, String busca, int pagina, int tamanho) {
        return buscarPaginado(serieId, busca, pagina, tamanho, null);
    }

    public List<Edicao> buscarPaginado(Long serieId, String busca, int pagina, int tamanho, TipoSerie tipoSerie) {
        if (busca == null || busca.isBlank()) {
            if (serieId != null) {
                return find("serie.id = ?1 order by numero", serieId).page(Page.of(pagina, tamanho)).list();
            }
            return find("order by serie.titulo, numero").page(Page.of(pagina, tamanho)).list();
        }

        ConsultaBusca consulta = montarConsultaBusca(busca);
        var query = entityManager.createNativeQuery(sqlBusca(serieId, consulta.termos(), false, tipoSerie), Edicao.class);
        aplicarParametrosBusca(query, serieId, consulta, tipoSerie);
        query.setFirstResult(pagina * tamanho);
        query.setMaxResults(tamanho);
        return query.getResultList();
    }

    public List<Edicao> buscarTodosComBusca(Long serieId, String busca) {
        if (busca == null || busca.isBlank()) {
            return serieId == null ? listAll() : find("serie.id", serieId).list();
        }

        ConsultaBusca consulta = montarConsultaBusca(busca);
        var query = entityManager.createNativeQuery(sqlBusca(serieId, consulta.termos(), false, null), Edicao.class);
        aplicarParametrosBusca(query, serieId, consulta, null);
        return query.getResultList();
    }

    public long contarComBusca(Long serieId, String busca) {
        return contarComBusca(serieId, busca, null);
    }

    public long contarComBusca(Long serieId, String busca, TipoSerie tipoSerie) {
        if (busca == null || busca.isBlank()) {
            return serieId == null ? count() : count("serie.id", serieId);
        }

        ConsultaBusca consulta = montarConsultaBusca(busca);
        var query = entityManager.createNativeQuery(sqlBusca(serieId, consulta.termos(), true, tipoSerie));
        aplicarParametrosBusca(query, serieId, consulta, tipoSerie);
        Number total = (Number) query.getSingleResult();
        return total.longValue();
    }

    /** Sugestões conservadoras quando a busca literal não encontrou nenhuma edição. */
    public List<Long> buscarIdsSeriesSemelhantes(String busca, TipoSerie tipoSerie) {
        String normalizado = normalizarCompacto(busca);
        if (normalizado.length() < 4) return List.of();
        String inicial = normalizado.substring(0, 1);
        @SuppressWarnings("unchecked")
        List<Object[]> candidatas = entityManager.createNativeQuery("""
                select s.id, s.titulo from series s
                 where s.tipo_serie = :tipo
                   and left(regexp_replace(lower(translate(s.titulo, :acentos, :semAcentos)),
                       '[^a-z0-9]+', '', 'g'), 1) = :inicial
                 order by s.titulo limit 600
                """)
                .setParameter("tipo", tipoSerie.name())
                .setParameter("acentos", ACENTOS)
                .setParameter("semAcentos", SEM_ACENTOS)
                .setParameter("inicial", inicial)
                .getResultList();
        return candidatas.stream()
                .map(c -> new SerieSemelhante(((Number) c[0]).longValue(),
                        distanciaEdicao(normalizado, normalizarCompacto((String) c[1]))))
                .filter(c -> c.distancia() <= Math.max(2, normalizado.length() / 5))
                .sorted(Comparator.comparingInt(SerieSemelhante::distancia))
                .limit(3).map(SerieSemelhante::id).toList();
    }

    public long contarPorSeries(List<Long> ids) {
        return ids.isEmpty() ? 0 : count("serie.id in ?1", ids);
    }

    public List<Edicao> buscarPorSeries(List<Long> ids, int pagina, int tamanho) {
        if (ids.isEmpty()) return List.of();
        return find("serie.id in ?1 order by serie.titulo, numero", ids)
                .page(Page.of(pagina, tamanho)).list();
    }

    private int distanciaEdicao(String a, String b) {
        int[] anterior = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) anterior[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int[] atual = new int[b.length() + 1];
            atual[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                atual[j] = Math.min(Math.min(atual[j - 1] + 1, anterior[j] + 1),
                        anterior[j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
            }
            anterior = atual;
        }
        return anterior[b.length()];
    }

    private record SerieSemelhante(Long id, int distancia) {}

    private String sqlBusca(Long serieId, List<String> termos, boolean contar, TipoSerie tipoSerie) {
        String select = contar ? "select count(*)" : "select ed.*";
        String ordem = contar ? "" : """
                 order by lower(s.titulo),
                          coalesce(s.volume, 2147483647),
                          case when ed.numero ~ '^[0-9]+' then 0 else 1 end,
                          length(substring(ed.numero from '^[0-9]+')),
                          substring(ed.numero from '^[0-9]+'),
                          lower(ed.numero),
                          ed.id
                """;
        String filtroSerie = serieId == null ? "" : " and s.id = :serieId";
        String filtroTipo = tipoSerie == null ? "" : " and s.tipo_serie = :tipoSerie";
        String condicaoBusca = construirCondicaoBusca(termos);

        return """
                %s
                  from edicoes ed
                  join series s on s.id = ed.serie_id
                  join editoras e on e.id = s.editora_id
                 where 1 = 1
                   %s
                   %s
                   and (%s)
                %s
                """.formatted(
                select,
                filtroSerie,
                filtroTipo,
                condicaoBusca,
                ordem);
    }

    private String construirCondicaoBusca(List<String> termos) {
        if (termos.isEmpty()) {
            return "(" + expressaoNormalizada("ed.numero") + " like :termoFallback"
                    + " or " + expressaoNormalizada("ed.titulo") + " like :termoFallback"
                    + " or " + expressaoNormalizada("ed.descricao") + " like :termoFallback"
                    + " or " + expressaoNormalizada("ed.nome_volume") + " like :termoFallback"
                    + " or " + expressaoNormalizada("s.titulo") + " like :termoFallback"
                    + " or lower('v' || coalesce(s.volume::text, '')) like :termoFallback"
                    + " or " + expressaoNormalizada("e.nome") + " like :termoFallback" + ")";
        }

        List<String> grupos = new ArrayList<>();
        for (int i = 0; i < termos.size(); i++) {
            String parametro = ":termo" + i;
            grupos.add("("
                    + expressaoNormalizada("ed.numero") + " like " + parametro
                    + " or " + expressaoNormalizada("ed.titulo") + " like " + parametro
                    + " or " + expressaoNormalizada("ed.descricao") + " like " + parametro
                    + " or " + expressaoNormalizada("ed.nome_volume") + " like " + parametro
                    + " or " + expressaoNormalizada("s.titulo") + " like " + parametro
                    + " or lower('v' || coalesce(s.volume::text, '')) like " + parametro
                    + " or " + expressaoNormalizada("e.nome") + " like " + parametro
                    + ")");
        }
        return String.join(" and ", grupos);
    }

    private String expressaoNormalizada(String coluna) {
        return "regexp_replace(lower(translate(coalesce(" + coluna + ", ''), '" + ACENTOS + "', '" + SEM_ACENTOS + "')), '[^a-z0-9]+', '', 'g')";
    }

    private String normalizarCompacto(String valor) {
        return Normalizer.normalize(valor.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replaceAll("[^a-z0-9]+", "");
    }

    private void aplicarParametrosBusca(
            jakarta.persistence.Query query, Long serieId, ConsultaBusca consulta, TipoSerie tipoSerie) {
        if (serieId != null) {
            query.setParameter("serieId", serieId);
        }
        if (tipoSerie != null) {
            query.setParameter("tipoSerie", tipoSerie.name());
        }

        if (consulta.termos().isEmpty()) {
            query.setParameter("termoFallback", "%" + consulta.termoFallback() + "%");
        }
        for (int i = 0; i < consulta.termos().size(); i++) {
            query.setParameter("termo" + i, "%" + consulta.termos().get(i) + "%");
        }
    }

    private ConsultaBusca montarConsultaBusca(String busca) {
        String termoFallback = normalizarCompacto(busca);
        List<String> termos = tokenizarBusca(busca).stream()
                .map(this::normalizarCompacto)
                .filter(termo -> !termo.isBlank())
                .toList();
        if (termos.isEmpty()) {
            termos = Collections.singletonList(termoFallback);
        }
        return new ConsultaBusca(termos, termoFallback);
    }

    private List<String> tokenizarBusca(String busca) {
        String[] bruto = Normalizer.normalize(busca, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .split("[^a-z0-9]+");
        List<String> termos = new ArrayList<>();
        for (String termo : bruto) {
            if (termo.length() >= 2 && !STOPWORDS.contains(termo)) {
                termos.add(termo);
            }
        }
        return new ArrayList<>(new LinkedHashSet<>(termos));
    }

    private record ConsultaBusca(List<String> termos, String termoFallback) {}
}
