-- Ultimate Spider-Man, Marvel Comics, volume 1 iniciado em 2000 (Comic Vine 7257).
-- Volume e numeracao: https://comicvine.gamespot.com/ultimate-spider-man/4050-7257/?page=3
-- As dez imagens abaixo foram abertas e conferidas pelo titulo e numero impressos.
-- Capas #2, #21 e #22: edicoes principais da galeria SpiderFan, conferidas no volume Comic Vine.
-- https://spiderfan.org/title/comics/ultimate_spiderman.html
INSERT INTO correspondencias_series_externas
    (fonte_externa, id_volume, titulo_catalogo, editora, ano_inicio, url_fonte)
VALUES ('COMICVINE', '7257', 'Ultimate Spider-Man (2000)', 'Marvel Comics', 2000,
        'https://comicvine.gamespot.com/ultimate-spider-man/4050-7257/')
ON CONFLICT DO NOTHING;

WITH capas(edicao_id, numero, id_comic_vine, pagina, imagem) AS (
    VALUES
        (6785, '2', '51620', 'ultimate-spider-man-2-growing-pains',
         'https://spiderfan.org/images/title/comics/ultimate_spiderman/002.jpg'),
        (6787, '4', '51622', 'ultimate-spider-man-4-with-great-power',
         'https://comicvine.gamespot.com/a/uploads/original/0/4/44576-7257-51622-1-ultimate-spider-man.jpg'),
        (6788, '5', '51623', 'ultimate-spider-man-5-life-lessons',
         'https://comicvine.gamespot.com/a/uploads/original/0/4/44577-7257-51623-1-ultimate-spider-man.jpg'),
        (6789, '6', '51624', 'ultimate-spider-man-6-big-time-super-hero',
         'https://comicvine.gamespot.com/a/uploads/original/0/4/44578-7257-51624-1-ultimate-spider-man.jpg'),
        (6790, '7', '51625', 'ultimate-spider-man-7-secret-identity',
         'https://comicvine.gamespot.com/a/uploads/original/0/4/44579-7257-51625-1-ultimate-spider-man.jpg'),
        (42634, '10', '69353', 'ultimate-spider-man-10-the-worst-thing',
         'https://comicvine.gamespot.com/a/uploads/original/0/4/51937-7257-69353-1-ultimate-spider-man.jpg'),
        (42667, '20', '74727', 'ultimate-spider-man-20-live',
         'https://comicvine.gamespot.com/a/uploads/original/0/4/74336-7257-74727-1-ultimate-spider-man.jpg'),
        (42671, '21', '74728', 'ultimate-spider-man-21-hunted',
         'https://spiderfan.org/images/title/comics/ultimate_spiderman/021.jpg'),
        (42675, '22', '74729', 'ultimate-spider-man-22-reflections-of',
         'https://spiderfan.org/images/title/comics/ultimate_spiderman/022.jpg'),
        (42680, '23', '74730', 'ultimate-spider-man-23-responsible',
         'https://comicvine.gamespot.com/a/uploads/original/0/4/54350-7257-74730-1-ultimate-spider-man.jpg')
)
UPDATE edicoes e
   SET url_capa = capas.imagem,
       id_comic_vine = capas.id_comic_vine,
       url_comic_vine = 'https://comicvine.gamespot.com/' || capas.pagina || '/4000-' || capas.id_comic_vine || '/',
       data_atualizacao = CURRENT_TIMESTAMP
  FROM capas, series s
  JOIN editoras editora ON editora.id = s.editora_id
 WHERE e.id = capas.edicao_id AND e.numero = capas.numero
   AND e.serie_id = s.id AND s.id = 677 AND s.tipo_serie = 'ESTRANGEIRA'
   AND s.titulo = 'Ultimate Spider-Man (2000)' AND s.ano_inicio = 2000 AND editora.nome = 'Marvel Comics'
   AND (NULLIF(BTRIM(e.url_capa), '') IS NULL
        OR (e.id = 42634 AND e.id_comic_vine = '55333'
            AND e.url_capa = 'https://comicvine.gamespot.com/a/uploads/original/0/4/46690-7515-55333-1-ultimate-marvel-team.jpg'));
