-- A consulta de republicações parte das histórias aprovadas da edição aberta.
CREATE INDEX IF NOT EXISTS idx_publicacoes_historias_edicao_aprovada
    ON publicacoes_historias (edicao_publicada_id, historia_id)
    WHERE status_validacao = 'APROVADA';
