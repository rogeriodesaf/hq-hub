-- Spider-Man (Marvel Comics, volume 1, 1990), Comic Vine 4421, e
-- Ultimate Spider-Man Super Special (Marvel Comics, volume 1, 2002), Comic Vine 19138.
-- As duas imagens foram abertas e conferidas pelo titulo, editora e numero impressos.
-- Spider-Man #51: capa principal do SpiderFan (https://spiderfan.org/title/comics/spiderman-3.html#051).
-- Super Special #1: capa da edicao de julho de 2002 em https://kapowhq.com/comics/ultimate-spider-man-special-2002/1.

INSERT INTO correspondencias_series_externas
    (fonte_externa, id_volume, titulo_catalogo, editora, ano_inicio, url_fonte)
VALUES
    ('COMICVINE', '4421', 'Spider-Man (1990)', 'Marvel Comics', 1990,
     'https://comicvine.gamespot.com/spider-man/4050-4421/'),
    ('COMICVINE', '19138', 'Ultimate Spider-Man Super Special (2002)', 'Marvel Comics', 2002,
     'https://comicvine.gamespot.com/ultimate-spider-man-super-special/4050-19138/')
ON CONFLICT DO NOTHING;

WITH alvos(edicao_id, serie_id, titulo, ano_inicio, numero, id_comic_vine, pagina, capa) AS (
    VALUES
        (751, 38, 'Spider-Man (1990)', 1990, '51', '64630',
         'https://comicvine.gamespot.com/spider-man-51-power-and-responsibility-part-3-a-he/4000-64630/',
         'https://spiderfan.org/images/title/comics/spiderman/051.jpg'),
        (42678, 4671, 'Ultimate Spider-Man Super Special (2002)', 2002, '1', '114448',
         'https://comicvine.gamespot.com/ultimate-spider-man-super-special-1/4000-114448/',
         'https://kapowhq.com/media/covers/b2/70143-lg.webp')
)
UPDATE edicoes e
   SET url_capa = a.capa,
       id_comic_vine = a.id_comic_vine,
       url_comic_vine = a.pagina,
       data_atualizacao = CURRENT_TIMESTAMP
  FROM alvos a
  JOIN series s ON s.id = a.serie_id AND s.titulo = a.titulo AND s.ano_inicio = a.ano_inicio
  JOIN editoras editora ON editora.id = s.editora_id AND editora.nome = 'Marvel Comics'
 WHERE e.id = a.edicao_id AND e.serie_id = s.id AND e.numero = a.numero
   AND s.tipo_serie = 'ESTRANGEIRA' AND NULLIF(BTRIM(e.url_capa), '') IS NULL
   AND (NULLIF(BTRIM(e.id_comic_vine), '') IS NULL OR e.id_comic_vine = a.id_comic_vine);
