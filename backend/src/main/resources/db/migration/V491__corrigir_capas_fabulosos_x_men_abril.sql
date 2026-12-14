-- Os Fabulosos X-Men, Abril, volume 1, janeiro de 1996 a julho de 2000.
-- Alvo em producao: https://hqhub.space/catalogo?serieId=5082
-- Referencia editorial: https://acervo.bn.gov.br/sophia_web/Acervo/Detalhe/1748765
-- Serie no Guia dos Quadrinhos: https://www.guiadosquadrinhos.com/capas/fabulosos-x-men-os/fxm0301
-- Fonte de todas as capas: https://excelsiorcomics.com.br/serie/os-fabulosos-x-men/
-- Em 2026-12-14, os 55 JPEGs (edicoes 1 a 55) retornaram HTTP 200, foram
-- decodificados e conferidos visualmente numero a numero. Cada imagem foi
-- extraida do anuncio identificado pelo numero da edicao nas paginas da serie.
-- A ficha de origem de cada edicao no catalogo permanece a do Guia.

DO $$
DECLARE
    serie_alvo CONSTANT BIGINT := 5082;
    quantidade_atualizada INTEGER;
BEGIN
    IF NOT EXISTS (
        SELECT 1
          FROM series serie
          JOIN editoras editora ON editora.id = serie.editora_id
         WHERE serie.id = serie_alvo
           AND lower(trim(serie.titulo)) = 'os fabulosos x-men'
           AND lower(trim(editora.nome)) = 'abril'
           AND serie.volume = 1
           AND serie.id_externo = 'abril|os fabulosos x-men|1'
    ) THEN
        RETURN;
    END IF;

    IF EXISTS (
        SELECT 1
          FROM generate_series(1, 55) AS esperado(numero)
         WHERE (SELECT count(*)
                  FROM edicoes edicao
                 WHERE edicao.serie_id = serie_alvo
                   AND hqhub_normalizar_identidade(edicao.numero) = esperado.numero::text) <> 1
    ) THEN
        RAISE EXCEPTION 'Serie 5082: esperada uma edicao por numero de 1 a 55';
    END IF;

    WITH capas(numero, caminho_validado) AS (
        VALUES
            ('1', '2012/07/os-fabulosos-x-men-1-360x557.jpg'),
            ('2', '2014/01/hpqscan000226-360x554.jpg'),
            ('3', '2012/07/os-fabulosos-x-men-3-360x558.jpg'),
            ('4', '2012/07/os-fabulosos-x-men-4-360x557.jpg'),
            ('5', '2012/07/os-fabulosos-x-men-5-360x556.jpg'),
            ('6', '2014/01/hpqscan000620-360x563.jpg'),
            ('7', '2014/01/hpqscan000718-360x556.jpg'),
            ('8', '2014/01/hpqscan000814-360x558.jpg'),
            ('9', '2014/01/hpqscan000913-360x563.jpg'),
            ('10', '2014/01/hpqscan001013-360x557.jpg'),
            ('11', '2014/01/hpqscan001114-360x554.jpg'),
            ('12', '2014/01/hpqscan001211-360x557.jpg'),
            ('13', '2014/01/hpqscan00139-360x549.jpg'),
            ('14', '2014/01/hpqscan001410-360x563.jpg'),
            ('15', '2014/01/hpqscan00159-360x560.jpg'),
            ('16', '2014/01/hpqscan00169-360x557.jpg'),
            ('17', '2014/01/hpqscan00177-360x558.jpg'),
            ('18', '2014/01/hpqscan00187-360x553.jpg'),
            ('19', '2014/01/hpqscan00197-360x550.jpg'),
            ('20', '2014/01/hpqscan00207-360x551.jpg'),
            ('21', '2014/01/hpqscan00213-360x541.jpg'),
            ('22', '2014/01/hpqscan00222-360x546.jpg'),
            ('23', '2014/01/hpqscan00231-360x555.jpg'),
            ('24', '2014/01/hpqscan00241-360x553.jpg'),
            ('25', '2014/01/hpqscan00251-360x548.jpg'),
            ('26', '2014/01/hpqscan00261-360x549.jpg'),
            ('27', '2014/01/hpqscan00271-360x550.jpg'),
            ('28', '2014/01/hpqscan00281-360x550.jpg'),
            ('29', '2014/01/hpqscan00291-360x547.jpg'),
            ('30', '2014/01/hpqscan00301-360x551.jpg'),
            ('31', '2014/01/hpqscan00311-360x551.jpg'),
            ('32', '2014/01/hpqscan00321-360x558.jpg'),
            ('33', '2014/01/hpqscan00331-360x556.jpg'),
            ('34', '2014/01/hpqscan00341-360x547.jpg'),
            ('35', '2014/01/hpqscan00351-360x550.jpg'),
            ('36', '2014/01/hpqscan00361-360x550.jpg'),
            ('37', '2014/01/hpqscan00371-360x552.jpg'),
            ('38', '2014/01/hpqscan00381-360x550.jpg'),
            ('39', '2014/01/hpqscan00391-360x553.jpg'),
            ('40', '2014/01/hpqscan00401-360x550.jpg'),
            ('41', '2014/01/hpqscan00411-360x556.jpg'),
            ('42', '2014/01/hpqscan00421-360x558.jpg'),
            ('43', '2014/01/hpqscan00431-360x551.jpg'),
            ('44', '2014/01/hpqscan00441-360x556.jpg'),
            ('45', '2014/01/hpqscan00451-360x554.jpg'),
            ('46', '2014/01/hpqscan0046-360x552.jpg'),
            ('47', '2014/01/hpqscan0047-360x541.jpg'),
            ('48', '2012/07/os-fabulosos-x-men-48-360x553.jpg'),
            ('49', '2014/01/hpqscan00491-360x551.jpg'),
            ('50', '2014/01/hpqscan0050-360x550.jpg'),
            ('51', '2014/01/hpqscan0051-360x552.jpg'),
            ('52', '2014/01/hpqscan0052-360x554.jpg'),
            ('53', '2014/01/hpqscan00531-360x550.jpg'),
            ('54', '2018/05/fabulosos-x-men-54-360x554.jpg'),
            ('55', '2017/02/os-fabulosos-x-men-55-360x556.jpg')
    )
    UPDATE edicoes edicao
       SET url_capa = 'https://excelsiorcomics.com.br/loja/wp-content/uploads/' || capas.caminho_validado,
           data_atualizacao = CURRENT_TIMESTAMP
      FROM capas
     WHERE edicao.serie_id = serie_alvo
       AND hqhub_normalizar_identidade(edicao.numero) = capas.numero;

    GET DIAGNOSTICS quantidade_atualizada = ROW_COUNT;
    IF quantidade_atualizada <> 55 THEN
        RAISE EXCEPTION 'Serie 5082: esperadas 55 capas atualizadas, obtidas %', quantidade_atualizada;
    END IF;
END $$;
