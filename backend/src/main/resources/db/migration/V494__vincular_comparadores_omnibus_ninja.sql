-- Referências do Omnibus Ninja verificadas por título, editora, edição e ISBN.
-- Não vincula o X-Treme X-Men Omnibus americano de 2022 à edição brasileira de 2024.
WITH alvos(id, serie_id, numero, isbn, paginas, url) AS (
    VALUES
        (2538, 273, 'UNICA', '9786525923468', 752,
         'https://www.omnibus.ninja/editions/atos-de-vinganca-omnibus/'),
        (13245, 1347, 'UNICA', '9786525922041', 116,
         'https://www.omnibus.ninja/editions/x-treme-x-men-um-novo-inicio-lendas-marvel/')
), confirmadas AS (
    UPDATE edicoes edicao
       SET codigo_barras = alvo.isbn,
           quantidade_paginas = coalesce(edicao.quantidade_paginas, alvo.paginas),
           data_atualizacao = CURRENT_TIMESTAMP
      FROM alvos alvo
      JOIN series serie ON serie.id = alvo.serie_id
      JOIN editoras editora ON editora.id = serie.editora_id
     WHERE edicao.id = alvo.id AND edicao.serie_id = alvo.serie_id
       AND edicao.numero = alvo.numero AND lower(trim(editora.nome)) = 'panini'
       AND lower(serie.titulo) IN ('atos de vingança omnibus', 'x-treme x-men: um novo início (lendas marvel)')
       AND coalesce(nullif(trim(edicao.codigo_barras), ''), alvo.isbn) = alvo.isbn
    RETURNING edicao.id, alvo.url
)
INSERT INTO links_edicoes (edicao_id, tipo, titulo, url, data_criacao, data_atualizacao)
SELECT id, 'REFERENCIA', 'Comparador de preços Omnibus Ninja', url, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
  FROM confirmadas
ON CONFLICT (edicao_id, url) DO NOTHING;

-- Destino confirmado do link Amazon encurtado da Saga do Clone nº 1 da Panini.
-- ISBN 9786525916989 / ASIN 6525916984, brochura de 148 páginas (Guia 178218).
UPDATE links_edicoes link
   SET url = 'https://www.amazon.com.br/Homem-Aranha-Saga-Clone-Vol/dp/6525916984?tag=hqrub-20',
       data_atualizacao = CURRENT_TIMESTAMP
  FROM edicoes edicao
 WHERE edicao.id = link.edicao_id AND edicao.id = 747 AND edicao.serie_id = 36
   AND edicao.id_externo = 'panini|homem-aranha: a saga do clone|1|1'
   AND edicao.numero = '1' AND link.tipo = 'AMAZON' AND link.url = 'https://link.amazon/B05NxifAt'
   AND NOT EXISTS (
       SELECT 1 FROM links_edicoes outro
       WHERE outro.edicao_id = edicao.id
         AND outro.url = 'https://www.amazon.com.br/Homem-Aranha-Saga-Clone-Vol/dp/6525916984?tag=hqrub-20'
   );

UPDATE edicoes
   SET codigo_barras = '9786525916989', data_atualizacao = CURRENT_TIMESTAMP
 WHERE id = 747 AND serie_id = 36 AND numero = '1'
   AND id_externo = 'panini|homem-aranha: a saga do clone|1|1'
   AND nullif(trim(codigo_barras), '') IS NULL;
