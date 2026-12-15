-- X-Men, 1ª Série, Abril, volume 1 (novembro de 1988 a julho de 2000).
-- Alvo: https://hqhub.space/catalogo?serieId=5088
-- Referência editorial: https://www.guiadosquadrinhos.com/capas/x-men-1-serie/xmn0303
-- Fonte única das capas: https://excelsiorcomics.com.br/serie/x-men-abril/
-- Auditoria de 2026-12-14: os 141 arquivos retornaram HTTP 200, foram
-- decodificados como imagem e conferidos visualmente, número a número, a partir
-- dos anúncios identificados como X-Men – 1ª Série (Abril) na galeria.
-- Em 2026-12-15, o catálogo tinha 119 edições. Faltavam a nº 13 e as nº 121–141.
-- A migração insere as edições ausentes e atualiza apenas a capa e o timestamp
-- das existentes. Os caminhos abaixo registram a correspondência da auditoria.

DO $$
DECLARE
    serie_alvo CONSTANT BIGINT := 5088;
    quantidade_processada INTEGER;
BEGIN
    IF NOT EXISTS (
        SELECT 1
          FROM series serie
          JOIN editoras editora ON editora.id = serie.editora_id
         WHERE serie.id = serie_alvo
           AND lower(trim(serie.titulo)) = 'x-men 1ª série'
           AND lower(trim(editora.nome)) = 'abril'
           AND serie.volume = 1
           AND serie.id_externo = 'abril|x-men 1ª série|1'
           AND serie.url_origem LIKE '%/xmn0303/%'
    ) THEN
        RETURN;
    END IF;

    WITH capas(numero, caminho_imagem, caminho_edicao) AS (
        VALUES
            ('1', '2018/07/x-men-abril-01-360x517.jpg', 'x-men-1a-serie-abril-1/'),
            ('2', '2016/08/x-men-abril-2-360x508.jpg', 'x-men-1a-serie-abril-2/'),
            ('3', '2016/08/x-men-abril-3-360x517.jpg', 'x-men-1a-serie-abril-3/'),
            ('4', '2016/12/x-men-4-360x514.jpg', 'x-men-1a-serie-abril-4/'),
            ('5', '2016/08/x-men-abril-5-360x516.jpg', 'x-men-1a-serie-abril-5/'),
            ('6', '2013/07/x-men-abril-7-360x501.jpg', 'x-men-1a-serie-abril-6/'),
            ('7', '2013/09/x-men-abril-7-360x515.jpg', 'x-men-1a-serie-abril-7/'),
            ('8', '2017/10/x-men-abril-08-360x507.jpg', 'x-men-1a-serie-abril-8/'),
            ('9', '2013/09/x-men-abril-9-360x509.jpg', 'x-men-1a-serie-abril-9/'),
            ('10', '2016/08/x-men-abril-10-360x515.jpg', 'x-men-1a-serie-abril-10/'),
            ('11', '2013/09/x-men-abril-11-360x507.jpg', 'x-men-1a-serie-abril-11/'),
            ('12', '2016/12/IMG_2882-360x515.jpg', 'x-men-1a-serie-abril-12/'),
            ('13', '2016/12/x-men-13-360x519.jpg', 'x-men-1a-serie-abril-13/'),
            ('14', '2016/12/x-men-14-360x521.jpg', 'x-men-1a-serie-abril-14/'),
            ('15', '2016/12/x-men-15-360x522.jpg', 'x-men-1a-serie-abril-15/'),
            ('16', '2016/12/x-men-16-360x519.jpg', 'x-men-1a-serie-abril-16/'),
            ('17', '2017/10/x-men-abril-17-360x502.jpg', 'x-men-1a-serie-abril-17/'),
            ('18', '2013/07/x-men-abril-18-360x514.jpg', 'x-men-1a-serie-abril-18/'),
            ('19', '2016/12/x-men-19-360x511.jpg', 'x-men-1a-serie-abril-19/'),
            ('20', '2016/12/x-men-20-360x506.jpg', 'x-men-1a-serie-abril-20/'),
            ('21', '2016/12/x-men-21-360x512.jpg', 'x-men-1a-serie-abril-21/'),
            ('22', '2016/08/x-men-abril-22-360x518.jpg', 'x-men-1a-serie-abril-22/'),
            ('23', '2016/08/x-men-abril-23-360x523.jpg', 'x-men-1a-serie-abril-23/'),
            ('24', '2017/10/x-men-abril-24-360x506.jpg', 'x-men-1a-serie-abril-24/'),
            ('25', '2017/10/x-men-abril-25-360x482.jpg', 'x-men-1a-serie-abril-25/'),
            ('26', '2017/10/x-men-abril-26-360x494.jpg', 'x-men-1a-serie-abril-26/'),
            ('27', '2017/10/x-men-abril-27-360x503.jpg', 'x-men-1a-serie-abril-27/'),
            ('28', '2016/08/x-men-abril-28-360x505.jpg', 'x-men-1a-serie-abril-28/'),
            ('29', '2017/10/x-men-abril-29-360x509.jpg', 'x-men-1a-serie-abril-29/'),
            ('30', '2017/10/x-men-abril-30-360x509.jpg', 'x-men-1a-serie-abril-30/'),
            ('31', '2017/10/x-men-abril-31-360x523.jpg', 'x-men-1a-serie-abril-31/'),
            ('32', '2016/12/x-men-32-360x511.jpg', 'x-men-1a-serie-abril-32/'),
            ('33', '2016/12/x-men-33-360x512.jpg', 'x-men-1a-serie-abril-33/'),
            ('34', '2016/12/x-men-34-360x541.jpg', 'x-men-1a-serie-abril-34/'),
            ('35', '2016/08/x-men-abril-35-360x507.jpg', 'x-men-1a-serie-abril-35/'),
            ('36', '2017/10/x-men-abril-36-360x518.jpg', 'x-men-1a-serie-abril-36/'),
            ('37', '2022/02/x-men-1a-serie-abril-37-360x498.jpeg', 'x-men-1a-serie-abril-37/'),
            ('38', '2016/08/x-men-abril-38-360x516.jpg', 'x-men-1a-serie-abril-38/'),
            ('39', '2016/08/x-men-abril-39-360x516.jpg', 'x-men-1a-serie-abril-39/'),
            ('40', '2017/10/x-men-abril-40-360x518.jpg', 'x-men-1a-serie-abril-40/'),
            ('41', '2016/08/x-men-abril-41-360x511.jpg', 'x-men-1a-serie-abril-41/'),
            ('42', '2017/10/x-men-abril-42-360x507.jpg', 'x-men-1a-serie-abril-42/'),
            ('43', '2017/10/x-men-abril-43-360x513.jpg', 'x-men-1a-serie-abril-43/'),
            ('44', '2017/10/x-men-abril-44-360x503.jpg', 'x-men-1a-serie-abril-44/'),
            ('45', '2017/10/x-men-abril-45-360x517.jpg', 'x-men-1a-serie-abril-45/'),
            ('46', '2016/08/x-men-abril-46-360x517.jpg', 'x-men-1a-serie-abril-46/'),
            ('47', '2017/07/x-men-abril-47-360x517.jpg', 'x-men-1a-serie-abril-47/'),
            ('48', '2017/07/x-men-abril-48-360x512.jpg', 'x-men-1a-serie-abril-48/'),
            ('49', '2016/08/x-men-abril-49-360x522.jpg', 'x-men-1a-serie-abril-49/'),
            ('50', '2016/08/x-men-abril-50-360x516.jpg', 'x-men-1a-serie-abril-50/'),
            ('51', '2016/08/x-men-abril-51-360x512.jpg', 'x-men-1a-serie-abril-51/'),
            ('52', '2016/08/x-men-abril-52-360x505.jpg', 'x-men-1a-serie-abril-52/'),
            ('53', '2013/09/x-men-abril-53-360x516.jpg', 'x-men-1a-serie-abril-53/'),
            ('54', '2013/09/x-men-abril-54-360x508.jpg', 'x-men-1a-serie-abril-54/'),
            ('55', '2016/08/x-men-abril-55-360x510.jpg', 'x-men-1a-serie-abril-55/'),
            ('56', '2016/08/x-men-abril-56-360x507.jpg', 'x-men-1a-serie-abril-56/'),
            ('57', '2016/08/x-men-abril-57-360x516.jpg', 'x-men-1a-serie-abril-57/'),
            ('58', '2016/08/x-men-abril-58-360x516.jpg', 'x-men-1a-serie-abril-58/'),
            ('59', '2016/12/x-men-59-360x505.jpg', 'x-men-1a-serie-abril-59/'),
            ('60', '2017/07/x-men-abril-60-360x507.jpg', 'x-men-1a-serie-abril-60/'),
            ('61', '2017/07/x-men-abril-61-360x517.jpg', 'x-men-1a-serie-abril-61/'),
            ('62', '2017/07/x-men-abril-62-360x514.jpg', 'x-men-1a-serie-abril-62/'),
            ('63', '2017/07/x-men-abril-63-360x514.jpg', 'x-men-1a-serie-abril-63/'),
            ('64', '2017/07/x-men-abril-64-360x518.jpg', 'x-men-1a-serie-abril-64/'),
            ('65', '2014/04/651-360x510.jpg', 'x-men-1a-serie-abril-65/'),
            ('66', '2016/12/x-men-66-360x510.jpg', 'x-men-1a-serie-abril-66/'),
            ('67', '2013/09/x-men-abril-67-360x503.jpg', 'x-men-1a-serie-abril-67/'),
            ('68', '2014/04/682-360x502.jpg', 'x-men-1a-serie-abril-68/'),
            ('69', '2013/04/x-men-abril-69-360x511.jpg', 'x-men-1a-serie-abril-69/'),
            ('70', '2013/04/x-men-abril-70-360x500.jpg', 'x-men-1a-serie-abril-70/'),
            ('71', '2013/04/x-men-abril-71-360x508.jpg', 'x-men-1a-serie-abril-71/'),
            ('72', '2013/04/x-men-abril-72-360x536.jpg', 'x-men-1a-serie-abril-72/'),
            ('73', '2013/04/x-men-abril-73-360x502.jpg', 'x-men-1a-serie-abril-73/'),
            ('74', '2013/04/x-men-abril-74-360x507.jpg', 'x-men-1a-serie-abril-74/'),
            ('75', '2013/04/x-men-abril-75-360x513.jpg', 'x-men-1a-serie-abril-75/'),
            ('76', '2013/04/x-men-abril-76-360x511.jpg', 'x-men-1a-serie-abril-76/'),
            ('77', '2013/04/x-men-abril-77-360x507.jpg', 'x-men-1a-serie-abril-77/'),
            ('78', '2013/04/x-men-abril-78-360x515.jpg', 'x-men-1a-serie-abril-78/'),
            ('79', '2013/04/x-men-abril-79-360x504.jpg', 'x-men-1a-serie-abril-79/'),
            ('80', '2013/04/x-men-abril-80-360x500.jpg', 'x-men-1a-serie-abril-80/'),
            ('81', '2013/04/x-men-abril-81-360x512.jpg', 'x-men-1a-serie-abril-81/'),
            ('82', '2011/10/xmenabril82-360x504.jpg', 'x-men-1a-serie-abril-82/'),
            ('83', '2011/10/xmenabril83-360x512.jpg', 'x-men-1a-serie-abril-83/'),
            ('84', '2013/04/x-men-abril-84-360x515.jpg', 'x-men-1a-serie-abril-84/'),
            ('85', '2013/04/x-men-abril-85-360x510.jpg', 'x-men-1a-serie-abril-85/'),
            ('86', '2013/04/x-men-abril-86-360x511.jpg', 'x-men-1a-serie-abril-86/'),
            ('87', '2013/04/x-men-abril-87-360x522.jpg', 'x-men-1a-serie-abril-87/'),
            ('88', '2013/04/x-men-abril-88-360x505.jpg', 'x-men-1a-serie-abril-88/'),
            ('89', '2013/09/x-men-abril-89-360x526.jpg', 'x-men-1a-serie-abril-89/'),
            ('90', '2013/09/x-men-abril-90-360x510.jpg', 'x-men-1a-serie-abril-90/'),
            ('91', '2013/09/x-men-abril-91-360x513.jpg', 'x-men-1a-serie-abril-91/'),
            ('92', '2013/09/x-men-abril-92-360x502.jpg', 'x-men-1a-serie-abril-92/'),
            ('93', '2013/09/x-men-abril-93-360x508.jpg', 'x-men-1a-serie-abril-93/'),
            ('94', '2013/09/x-men-abril-94-360x502.jpg', 'x-men-1a-serie-abril-94/'),
            ('95', '2013/09/x-men-abril-95-360x506.jpg', 'x-men-1a-serie-abril-95/'),
            ('96', '2013/09/x-men-abril-96-360x514.jpg', 'x-men-1a-serie-abril-96/'),
            ('97', '2013/09/x-men-abril-97-360x520.jpg', 'x-men-1a-serie-abril-97/'),
            ('98', '2013/09/x-men-abril-98-360x508.jpg', 'x-men-1a-serie-abril-98/'),
            ('99', '2013/09/x-men-abril-99-360x505.jpg', 'x-men-1a-serie-abril-99/'),
            ('100', '2013/09/x-men-abril-100-360x501.jpg', 'x-men-1a-serie-abril-100/'),
            ('101', '2013/09/x-men-abril-101-360x514.jpg', 'x-men-1a-serie-abril-101/'),
            ('102', '2013/09/x-men-abril-102-360x509.jpg', 'x-men-1a-serie-abril-102/'),
            ('103', '2013/09/x-men-abril-103-360x515.jpg', 'x-men-1a-serie-abril-103/'),
            ('104', '2013/09/x-men-abril-104-360x511.jpg', 'x-men-1a-serie-abril-104/'),
            ('105', '2013/09/x-men-abril-105-360x513.jpg', 'x-men-1a-serie-abril-105/'),
            ('106', '2013/09/x-men-abril-106-360x513.jpg', 'x-men-1a-serie-abril-106/'),
            ('107', '2013/09/x-men-abril-107-360x553.jpg', 'x-men-1a-serie-abril-107/'),
            ('108', '2013/09/x-men-abril-108-360x550.jpg', 'x-men-1a-serie-abril-108/'),
            ('109', '2013/09/x-men-abril-109-360x595.jpg', 'x-men-1a-serie-abril-109/'),
            ('110', '2013/09/x-men-abril-110-360x575.jpg', 'x-men-1a-serie-abril-110/'),
            ('111', '2013/09/x-men-abril-111-360x555.jpg', 'x-men-1a-serie-abril-111/'),
            ('112', '2013/09/x-men-abril-112-360x553.jpg', 'x-men-1a-serie-abril-112/'),
            ('113', '2014/05/113-360x568.jpg', 'x-men-1a-serie-abril-113/'),
            ('114', '2014/05/114-360x561.jpg', 'x-men-1a-serie-abril-114/'),
            ('115', '2014/05/115-360x553.jpg', 'x-men-1a-serie-abril-115/'),
            ('116', '2014/05/116-360x554.jpg', 'x-men-1a-serie-abril-116/'),
            ('117', '2014/05/117-360x554.jpg', 'x-men-1a-serie-abril-117/'),
            ('118', '2014/05/1181-360x554.jpg', 'x-men-1a-serie-abril-118/'),
            ('119', '2014/05/1191-360x555.jpg', 'x-men-1a-serie-abril-119/'),
            ('120', '2014/05/120-360x563.jpg', 'x-men-1a-serie-abril-120/'),
            ('121', '2014/05/1211-360x553.jpg', 'x-men-1a-serie-abril-121/'),
            ('122', '2014/05/1221-360x552.jpg', 'x-men-1a-serie-abril-122/'),
            ('123', '2014/04/123-360x558.jpg', 'x-men-1a-serie-abril-123/'),
            ('124', '2014/04/124-360x559.jpg', 'x-men-1a-serie-abril-124/'),
            ('125', '2014/04/125-360x546.jpg', 'x-men-1a-serie-abril-125/'),
            ('126', '2014/04/126-360x566.jpg', 'x-men-1a-serie-abril-126/'),
            ('127', '2014/04/127-360x553.jpg', 'x-men-1a-serie-abril-127/'),
            ('128', '2014/04/128-360x556.jpg', 'x-men-1a-serie-abril-128/'),
            ('129', '2014/05/129-360x548.jpg', 'x-men-1a-serie-abril-129/'),
            ('130', '2014/05/130-360x567.jpg', 'x-men-1a-serie-abril-130/'),
            ('131', '2014/05/131-360x571.jpg', 'x-men-1a-serie-abril-131/'),
            ('132', '2014/05/132-360x563.jpg', 'x-men-1a-serie-abril-132/'),
            ('133', '2014/05/133-360x561.jpg', 'x-men-1a-serie-abril-133/'),
            ('134', '2014/04/134-360x560.jpg', 'x-men-1a-serie-abril-134/'),
            ('135', '2014/05/135-360x556.jpg', 'x-men-1a-serie-abril-135/'),
            ('136', '2014/05/136-360x556.jpg', 'x-men-1a-serie-abril-136/'),
            ('137', '2014/05/137-360x559.jpg', 'x-men-1a-serie-abril-137/'),
            ('138', '2014/05/138-360x551.jpg', 'x-men-1a-serie-abril-138/'),
            ('139', '2014/05/139-360x554.jpg', 'x-men-1a-serie-abril-139/'),
            ('140', '2018/04/x-men-abril-140-360x542.jpg', 'x-men-1a-serie-abril-140/'),
            ('141', '2016/12/x-men-141-360x553.jpg', 'x-men-1a-serie-abril-141/')
    )
    INSERT INTO edicoes (
        numero, url_capa, fonte_externa, id_externo, url_origem,
        serie_id, data_criacao, data_atualizacao
    )
    SELECT
        capa.numero,
        'https://excelsiorcomics.com.br/loja/wp-content/uploads/' || capa.caminho_imagem,
        'EXCELSIOR',
        'x-men-abril-1a-serie-' || capa.numero,
        'https://excelsiorcomics.com.br/produto/' || capa.caminho_edicao,
        serie_alvo,
        CURRENT_TIMESTAMP,
        CURRENT_TIMESTAMP
    FROM capas capa
    ON CONFLICT (serie_id, hqhub_normalizar_identidade(numero))
    DO UPDATE SET
        url_capa = EXCLUDED.url_capa,
        data_atualizacao = EXCLUDED.data_atualizacao;

    GET DIAGNOSTICS quantidade_processada = ROW_COUNT;
    IF quantidade_processada <> 141 THEN
        RAISE EXCEPTION 'Serie 5088: esperadas 141 capas, obtidas %', quantidade_processada;
    END IF;
END $$;
