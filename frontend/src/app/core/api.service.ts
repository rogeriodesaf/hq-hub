import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { map } from 'rxjs';

import { environment } from '../../environments/environment';
import { normalizarUrlMidia } from './midia-url';

import {
  Anuncio,
  AnuncioPublico,
  Amizade,
  CadastroAnuncio,
  ColecaoResumo,
  ConfiguracaoColecao,
  CadastroItemColecao,
  CadastroSerieItemColecao,
  CadastroCompraPlanejada,
  CalculoInflacao,
  CompraPlanejada,
  ContatoAnuncio,
  ConteudoEdicao,
  ConversaDireta,
  ContribuicaoCatalogo,
  CapaEdicao,
  DetalheCatalogoPublico,
  CruzamentoEdicao,
  Edicao,
  EditoraResumo,
  EdicaoComicVine,
  EstanteEditora,
  EstanteCompartilhada,
  PostagemColecaoPublica,
  EstatisticasPublicasColecao,
  EstatisticasCatalogo,
  GeracaoRascunhoImportacao,
  ColetaGuia,
  GeracaoRascunhoGcd,
  SerieGcd,
  Historia,
  HistoriaLeitura,
  VisualizacaoHistoriaLeitura,
  InteracaoItemColecao,
  InteracaoSocialColecao,
  InteracoesColecaoUsuario,
  ItemColecao,
  LinkEdicao,
  PrecoLoja,
  OfertaOmnibusNinja,
  MensagemDireta,
  NotificacaoSocial,
  PaginaResposta,
  PessoaComicVine,
  PostagemFeed,
  PostagemPublica,
  PartnerChannel,
  RelatedVideoInput,
  ImagemFeed,
  PublicacaoRelacionada,
  PublicacaoHistoria,
  ProgressoColecoesOriginal,
  PublicacaoRelacionadaGuia,
  PublicacoesBrasileirasEdicaoOriginal,
  ResultadoDeduplicacaoEdicoes,
  ResultadoDeduplicacaoSeries,
  ResultadoPesquisaCatalogo,
  ResultadoCadastroSerieItemColecao,
  ResultadoImportacaoCatalogo,
  ResultadoBackfillComicVine,
  ResultadoVinculosEditoriais,
  ResultadoImportacaoCapas,
  PreviaConteudoOriginalPanini,
  ResultadoCadastroConteudoOriginalPanini,
  ResultadoCadastroEdicoesOriginaisPanini,
  ResultadoCadastroEdicaoBrasileiraPanini,
  PreviaProdutoMythos,
  ResultadoCadastroEdicaoBrasileiraMythos,
  CandidatoEdicaoOriginalPanini,
  RespostaAssistente,
  AssistenteFaqBase,
  Serie,
  TipoContribuicaoCatalogo,
  StatusPublicacaoHistoria,
  TipoConteudoEdicao,
  TipoPublicacaoHistoria,
  Usuario,
  VolumeComicVine,
  OrdemLeituraResumo,
  OrdemLeituraDetalhe,
  ItemOrdemLeitura,
} from './modelos';

@Injectable({ providedIn: 'root' })
export class ApiService {
  private readonly http = inject(HttpClient);

  obterResumoColecao() {
    return this.http.get<ColecaoResumo>('/api/colecao/resumo');
  }

  listarOrdensLeitura() {
    return this.http.get<OrdemLeituraResumo[]>('/api/ordens-leitura', { params: this.parametrosSemCache() });
  }

  obterOrdemLeitura(slug: string) {
    return this.http.get<OrdemLeituraDetalhe>(`/api/ordens-leitura/${encodeURIComponent(slug)}`, {
      params: this.parametrosSemCache(),
    });
  }

  obterOrdemLeituraPublica(slug: string) {
    return this.http.get<OrdemLeituraDetalhe>(`/api/publico/ordens-leitura/${encodeURIComponent(slug)}`, {
      params: this.parametrosSemCache(),
    });
  }

  obterPublicacoesRelacionadasGuia(slug: string, itemId: number) {
    return this.http.get<PublicacaoRelacionadaGuia[]>(`/api/publico/ordens-leitura/${encodeURIComponent(slug)}/itens/${itemId}/publicacoes-relacionadas`);
  }

  atualizarProgressoOrdem(itemId: number, lido: boolean) {
    return this.http.put<ItemOrdemLeitura>(`/api/ordens-leitura/itens/${itemId}/progresso`, { lido });
  }

  private parametrosSemCache() {
    return new HttpParams().set('_atualizacao', Date.now().toString());
  }

  obterConfiguracaoColecao() {
    return this.http.get<ConfiguracaoColecao>('/api/colecao/configuracao');
  }

  atualizarConfiguracaoColecao(dto: {
    visibilidadeColecao: 'PRIVADA' | 'AMIGOS' | 'PUBLICA';
    visibilidadeAtividades: 'PRIVADA' | 'AMIGOS' | 'PUBLICA';
    exibirValorColecao: boolean;
  }) {
    return this.http.put<ConfiguracaoColecao>('/api/colecao/configuracao', dto);
  }

  listarFeed(pagina = 0, tamanho = 20) {
    const params = new HttpParams()
      .set('pagina', pagina)
      .set('tamanho', tamanho);
    return this.http.get<PostagemFeed[]>('/api/feed', { params }).pipe(
      map((postagens) => postagens.map((postagem) => this.normalizarPostagem(postagem))),
    );
  }

  listarLancamentosFeed(tamanho = 8) {
    return this.http.get<PostagemFeed[]>('/api/feed/lancamentos', {
      params: new HttpParams().set('tamanho', tamanho),
    }).pipe(map((postagens) => postagens.map((postagem) => this.normalizarPostagem(postagem))));
  }

  obterFeedUsuario(usuarioId: number, pagina = 0, tamanho = 20) {
    const params = new HttpParams()
      .set('pagina', pagina)
      .set('tamanho', tamanho);
    return this.http.get<PostagemFeed[]>(`/api/feed/usuarios/${usuarioId}`, { params }).pipe(
      map((postagens) => postagens.map((postagem) => this.normalizarPostagem(postagem))),
    );
  }

  enviarImagensFeed(arquivos: File[]) {
    const dados = new FormData();
    arquivos.forEach((arquivo) => dados.append('imagens', arquivo));
    return this.http.post<ImagemFeed[]>('/api/feed/imagens', dados).pipe(
      map((imagens) => imagens.map((imagem) => this.normalizarImagem(imagem))),
    );
  }

  publicarNoFeed(dto: {
    conteudo: string;
    urlImagem: string | null;
    imagens?: ImagemFeed[];
    relatedVideos?: RelatedVideoInput[];
    partnerChannel?: PartnerChannel | null;
    lancamento?: { edicaoId: number; dataLancamento: string | null } | null;
  }) {
    return this.http.post<PostagemFeed>('/api/feed', dto).pipe(map((postagem) => this.normalizarPostagem(postagem)));
  }

  atualizarPostagemFeed(postagemId: number, conteudo: string) {
    return this.http
      .put<PostagemFeed>(`/api/feed/${postagemId}`, { conteudo })
      .pipe(map((postagem) => this.normalizarPostagem(postagem)));
  }

  alternarFixacaoPostagem(postagemId: number) {
    return this.http
      .post<PostagemFeed>(`/api/feed/${postagemId}/fixacao`, {})
      .pipe(map((postagem) => this.normalizarPostagem(postagem)));
  }

  atualizarVideosRelacionados(postagemId: number, relatedVideos: RelatedVideoInput[]) {
    return this.http
      .put<PostagemFeed>(`/api/feed/${postagemId}/videos-relacionados`, { relatedVideos })
      .pipe(map((postagem) => this.normalizarPostagem(postagem)));
  }

  atualizarCanalParceiro(postagemId: number, partnerChannel: PartnerChannel) {
    return this.http
      .put<PostagemFeed>(`/api/feed/${postagemId}/canal-parceiro`, { partnerChannel })
      .pipe(map((postagem) => this.normalizarPostagem(postagem)));
  }

  removerCanalParceiro(postagemId: number) {
    return this.http
      .delete<PostagemFeed>(`/api/feed/${postagemId}/canal-parceiro`)
      .pipe(map((postagem) => this.normalizarPostagem(postagem)));
  }

  alternarCurtidaPostagem(id: number) {
    return this.http
      .post<PostagemFeed>(`/api/feed/${id}/curtidas`, {})
      .pipe(map((postagem) => this.normalizarPostagem(postagem)));
  }

  comentarPostagem(id: number, texto: string) {
    return this.http
      .post<PostagemFeed>(`/api/feed/${id}/comentarios`, { texto })
      .pipe(map((postagem) => this.normalizarPostagem(postagem)));
  }

  alternarCurtidaComentario(postagemId: number, comentarioId: number) {
    return this.http
      .post<PostagemFeed>(`/api/feed/${postagemId}/comentarios/${comentarioId}/curtidas`, {})
      .pipe(map((postagem) => this.normalizarPostagem(postagem)));
  }

  removerPostagemFeed(id: number) {
    return this.http.delete<void>(`/api/feed/${id}`);
  }

  removerComentarioFeed(postagemId: number, comentarioId: number) {
    return this.http
      .delete<PostagemFeed>(`/api/feed/${postagemId}/comentarios/${comentarioId}`)
      .pipe(map((postagem) => this.normalizarPostagem(postagem)));
  }

  listarSeries(
    busca = '',
    pagina = 0,
    tamanho = 12,
    inicial = '',
    tipo: 'BRASILEIRA' | 'ESTRANGEIRA' = 'BRASILEIRA',
    editoraId?: number | null,
  ) {
    let params = new HttpParams()
      .set('busca', busca)
      .set('pagina', pagina)
      .set('tamanho', tamanho)
      .set('tipo', tipo);

    if (inicial) {
      params = params.set('inicial', inicial);
    }

    if (editoraId) {
      params = params.set('editoraId', editoraId);
    }

    return this.http.get<PaginaResposta<Serie>>('/api/series', { params });
  }

  buscarSeriePorId(id: number) {
    return this.http.get<Serie>(`/api/series/${id}`);
  }

  obterEstatisticasCatalogo() {
    return this.http.get<EstatisticasCatalogo>('/api/catalogo-publico/estatisticas');
  }

  obterSerieCatalogoPublica(id: number, pagina = 0, tamanho = 24) {
    const params = new HttpParams()
      .set('pagina', pagina)
      .set('tamanho', tamanho);
    return this.http.get<{ serie: Serie; edicoes: PaginaResposta<Edicao> }>(
      `/api/compartilhar/catalogo/series/${id}`,
      { params },
    );
  }

  listarEdicoes(busca = '', pagina = 0, tamanho = 24, serieId?: number) {
    let params = new HttpParams()
      .set('busca', busca)
      .set('pagina', pagina)
      .set('tamanho', tamanho);

    if (serieId) {
      params = params.set('serieId', serieId);
    }

    return this.http.get<PaginaResposta<Edicao>>('/api/edicoes', { params });
  }

  buscarEdicaoPorId(id: number) {
    return this.http.get<Edicao>(`/api/edicoes/${id}`);
  }

  atualizarCapaEdicao(id: number, urlCapa: string) {
    return this.http.patch<Edicao>(`/api/edicoes/${id}/capa`, { urlCapa });
  }

  listarCapasEdicao(edicaoId: number) {
    return this.http.get<CapaEdicao[]>(`/api/edicoes/${edicaoId}/capas`);
  }

  enviarCapaEdicaoArquivo(edicaoId: number, arquivo: File) {
    const dados = new FormData();
    dados.append('arquivo', arquivo);
    return this.http.post<CapaEdicao>(`/api/edicoes/${edicaoId}/capas/upload`, dados);
  }

  enviarCapaEdicaoUrl(edicaoId: number, urlImagem: string) {
    return this.http.post<CapaEdicao>(`/api/edicoes/${edicaoId}/capas/url`, { urlImagem });
  }

  importarCapasJson(itens: Array<{ idEdicao: number; urlImagem: string }>) {
    return this.http.post<ResultadoImportacaoCapas>('/api/capas/importar-json', itens);
  }

  aprovarCapaEdicao(capaId: number) {
    return this.http.patch<CapaEdicao>(`/api/capas/${capaId}/aprovar`, {});
  }

  rejeitarCapaEdicao(capaId: number) {
    return this.http.patch<CapaEdicao>(`/api/capas/${capaId}/rejeitar`, {});
  }

  pesquisarCatalogo(
    termo: string,
    pagina = 0,
    tamanho = 20,
    rapido = false,
    tipo: 'BRASILEIRA' | 'ESTRANGEIRA' = 'BRASILEIRA',
  ) {
    const params = new HttpParams()
      .set('termo', termo)
      .set('pagina', pagina)
      .set('tamanho', tamanho)
      .set('rapido', rapido)
      .set('tipo', tipo);

    return this.http.get<PaginaResposta<ResultadoPesquisaCatalogo>>('/api/catalogo/pesquisa', { params });
  }

  pesquisarCatalogoPublico(termo: string, pagina = 0, tamanho = 20) {
    const params = new HttpParams().set('termo', termo).set('pagina', pagina).set('tamanho', tamanho);
    return this.http.get<PaginaResposta<ResultadoPesquisaCatalogo>>('/api/catalogo-publico/pesquisa', { params });
  }

  listarUsuarios(busca = '') {
    let params = new HttpParams();
    if (busca.trim()) {
      params = params.set('busca', busca.trim());
    }

    return this.http.get<Usuario[]>('/api/usuarios', { params }).pipe(map((usuarios) => usuarios.map((usuario) => this.normalizarUsuario(usuario))));
  }

  cadastrarColaborador(dto: { nome: string; email: string; senha: string | null }) {
    return this.http.post<Usuario>('/api/usuarios/colaboradores', dto).pipe(map((usuario) => this.normalizarUsuario(usuario)));
  }

  obterMeuPerfil() {
    return this.http.get<Usuario>('/api/usuarios/me').pipe(map((usuario) => this.normalizarUsuario(usuario)));
  }

  atualizarMeuPerfil(dto: { nome: string; bio: string | null }) {
    return this.http.put<Usuario>('/api/usuarios/me/perfil', dto).pipe(map((usuario) => this.normalizarUsuario(usuario)));
  }

  atualizarMinhaSenha(dto: { senhaAtual: string; novaSenha: string }) {
    return this.http.put<void>('/api/usuarios/me/senha', dto);
  }

  atualizarFotoPerfil(arquivo: File) {
    const dados = new FormData();
    dados.append('foto', arquivo);
    return this.http.post<Usuario>('/api/usuarios/me/foto', dados).pipe(map((usuario) => this.normalizarUsuario(usuario)));
  }

  atualizarCapaPerfil(arquivo: File) {
    const dados = new FormData();
    dados.append('capa', arquivo);
    return this.http.post<Usuario>('/api/usuarios/me/capa', dados).pipe(map((usuario) => this.normalizarUsuario(usuario)));
  }

  obterPerfilUsuario(id: number) {
    return this.http.get<Usuario>(`/api/usuarios/${id}`).pipe(map((usuario) => this.normalizarUsuario(usuario)));
  }

  obterRelacionamentoAmizade(usuarioId: number) {
    return this.http.get<Amizade | null>(`/api/amizades/relacionamento/${usuarioId}`);
  }

  obterEstantePublica(usuarioId: number) {
    return this.http.get<EstanteEditora[]>(`/api/estante/usuarios/${usuarioId}`);
  }

  obterEstantePublicaPaginada(usuarioId: number, pagina = 0, tamanho = 24, busca = '') {
    let params = new HttpParams()
      .set('pagina', pagina)
      .set('tamanho', tamanho);
    if (busca) params = params.set('busca', busca);
    return this.http.get<PaginaResposta<EstanteEditora>>(`/api/estante/usuarios/${usuarioId}/paginada`, { params });
  }

  obterInteracoesColecao(usuarioId: number, itemColecaoIds: number[] = []) {
    let params = new HttpParams();
    if (itemColecaoIds.length) {
      params = params.set('itens', itemColecaoIds.join(','));
    }
    return this.http.get<InteracoesColecaoUsuario>(`/api/colecao/social/usuarios/${usuarioId}`, { params }).pipe(
      map((interacoes) => this.normalizarInteracoesColecao(interacoes)),
    );
  }

  alternarCurtidaColecao(usuarioId: number) {
    return this.http
      .post<InteracaoSocialColecao>(`/api/colecao/social/usuarios/${usuarioId}/curtidas`, {})
      .pipe(map((interacao) => this.normalizarInteracaoSocial(interacao)));
  }

  comentarColecao(usuarioId: number, texto: string) {
    return this.http
      .post<InteracaoSocialColecao>(`/api/colecao/social/usuarios/${usuarioId}/comentarios`, { texto })
      .pipe(map((interacao) => this.normalizarInteracaoSocial(interacao)));
  }

  removerComentarioColecao(usuarioId: number, comentarioId: number) {
    return this.http
      .delete<InteracaoSocialColecao>(`/api/colecao/social/usuarios/${usuarioId}/comentarios/${comentarioId}`)
      .pipe(map((interacao) => this.normalizarInteracaoSocial(interacao)));
  }

  alternarCurtidaItemColecao(itemColecaoId: number) {
    return this.http
      .post<InteracaoItemColecao>(`/api/colecao/social/itens/${itemColecaoId}/curtidas`, {})
      .pipe(map((interacao) => this.normalizarInteracaoItem(interacao)));
  }

  comentarItemColecao(itemColecaoId: number, texto: string) {
    return this.http
      .post<InteracaoItemColecao>(`/api/colecao/social/itens/${itemColecaoId}/comentarios`, { texto })
      .pipe(map((interacao) => this.normalizarInteracaoItem(interacao)));
  }

  removerComentarioItemColecao(itemColecaoId: number, comentarioId: number) {
    return this.http
      .delete<InteracaoItemColecao>(`/api/colecao/social/itens/${itemColecaoId}/comentarios/${comentarioId}`)
      .pipe(map((interacao) => this.normalizarInteracaoItem(interacao)));
  }

  obterEstatisticasPublicasColecao(usuarioId: number) {
    return this.http.get<EstatisticasPublicasColecao>(`/api/colecao/resumo/usuarios/${usuarioId}`);
  }

  listarEditoras() {
    return this.http.get<EditoraResumo[]>('/api/editoras');
  }

  cadastrarEditora(dto: {
    nome: string;
    descricao: string | null;
    paisOrigem: string | null;
    fonteExterna: string | null;
    idExterno: string | null;
    urlOrigem: string | null;
  }) {
    return this.http.post<EditoraResumo>('/api/editoras', dto);
  }

  cadastrarSerie(dto: {
    titulo: string;
    descricao: string | null;
    anoInicio: number | null;
    anoFim: number | null;
    volume: number | null;
    ordemCronologica: number | null;
    fonteExterna: string | null;
    idExterno: string | null;
    urlOrigem: string | null;
    editoraId: number;
  }) {
    return this.http.post<Serie>('/api/series', dto);
  }

  cadastrarSerieComEdicoes(dto: {
    serie: {
      titulo: string;
      descricao: string | null;
      anoInicio: number | null;
      anoFim: number | null;
      volume: number | null;
      ordemCronologica: number | null;
      fonteExterna: string | null;
      idExterno: string | null;
      urlOrigem: string | null;
      editoraId: number;
    };
    geracaoAutomaticaEdicoes: {
      quantidade: number;
      numeroInicial: number | null;
      intervalo: number | null;
    };
  }) {
    return this.http.post<Serie>('/api/series/com-edicoes', dto);
  }

  atualizarSerie(id: number, dto: {
    titulo: string;
    descricao: string | null;
    anoInicio: number | null;
    anoFim: number | null;
    volume: number | null;
    ordemCronologica: number | null;
    fonteExterna: string | null;
    idExterno: string | null;
    urlOrigem: string | null;
    editoraId: number;
  }) {
    return this.http.put<Serie>(`/api/series/${id}`, dto);
  }

  removerSerie(id: number) {
    return this.http.delete<void>(`/api/series/${id}`);
  }

  removerSerieDuplicada(id: number) {
    return this.http.delete<void>(`/api/series/${id}/duplicata`);
  }

  cadastrarEdicao(dto: {
    numero: string;
    titulo: string | null;
    descricao: string | null;
    dataPublicacao: string | null;
    urlCapa: string | null;
    codigoBarras: string | null;
    quantidadePaginas: number | null;
    precoCapa: number | null;
    formato: string | null;
    fonteExterna: string | null;
    idExterno: string | null;
    urlOrigem: string | null;
    serieId: number;
  }) {
    return this.http.post<Edicao>('/api/edicoes', dto);
  }

  atualizarEdicao(id: number, dto: {
    numero: string;
    titulo: string | null;
    descricao: string | null;
    dataPublicacao: string | null;
    urlCapa: string | null;
    codigoBarras: string | null;
    quantidadePaginas: number | null;
    precoCapa: number | null;
    formato: string | null;
    fonteExterna: string | null;
    idExterno: string | null;
    urlOrigem: string | null;
    serieId: number;
  }) {
    return this.http.put<Edicao>(`/api/edicoes/${id}`, dto);
  }

  removerEdicao(id: number) {
    return this.http.delete<void>(`/api/edicoes/${id}`);
  }

  buscarVolumesComicVine(termo: string, pagina = 0, tamanho = 12) {
    const params = new HttpParams()
      .set('termo', termo)
      .set('pagina', pagina)
      .set('tamanho', tamanho);

    return this.http.get<PaginaResposta<VolumeComicVine>>('/api/integracoes-externas/COMICVINE/volumes', {
      params,
    });
  }

  buscarEdicoesComicVine(idVolume: string, pagina = 0, tamanho = 24, idPessoa?: string, papel?: string) {
    let params = new HttpParams().set('pagina', pagina).set('tamanho', tamanho);

    if (idPessoa) {
      params = params.set('idPessoa', idPessoa);
    }
    if (papel) {
      params = params.set('papel', papel);
    }

    return this.http.get<PaginaResposta<EdicaoComicVine>>(
      `/api/integracoes-externas/COMICVINE/volumes/${idVolume}/edicoes`,
      { params },
    );
  }

  buscarEdicoesComicVinePorTermo(termo: string, pagina = 0, tamanho = 20) {
    const params = new HttpParams()
      .set('termo', termo)
      .set('pagina', pagina)
      .set('tamanho', tamanho);

    return this.http.get<PaginaResposta<EdicaoComicVine>>('/api/integracoes-externas/COMICVINE/edicoes', { params });
  }

  resolverEdicaoComicVine(serie: string, numero: string) {
    const params = new HttpParams()
      .set('serie', serie)
      .set('numero', numero);

    return this.http.get<EdicaoComicVine>('/api/integracoes-externas/COMICVINE/edicoes/resolver', { params });
  }

  buscarDetalheEdicaoComicVine(idEdicao: string) {
    return this.http.get<EdicaoComicVine>(`/api/integracoes-externas/COMICVINE/edicoes/${idEdicao}/detalhes`);
  }

  buscarPessoasComicVine(termo: string, pagina = 0, tamanho = 8) {
    const params = new HttpParams()
      .set('termo', termo)
      .set('pagina', pagina)
      .set('tamanho', tamanho);

    return this.http.get<PaginaResposta<PessoaComicVine>>('/api/integracoes-externas/COMICVINE/pessoas', { params });
  }

  buscarDetalhePessoaComicVine(idPessoa: string) {
    return this.http.get<PessoaComicVine>(`/api/integracoes-externas/COMICVINE/pessoas/${idPessoa}/detalhes`);
  }

  obterEstante() {
    return this.http.get<EstanteEditora[]>('/api/estante');
  }

  obterEstantePaginada(busca = '', statusLeitura: 'TODAS' | 'LIDO' | 'NAO_LIDO' = 'TODAS', pagina = 0, tamanho = 48) {
    let params = new HttpParams()
      .set('busca', busca)
      .set('pagina', pagina)
      .set('tamanho', tamanho);

    if (statusLeitura !== 'TODAS') {
      params = params.set('statusLeitura', statusLeitura);
    }

    return this.http.get<PaginaResposta<EstanteEditora>>('/api/estante/paginada', { params });
  }

  cadastrarItemColecao(dto: CadastroItemColecao) {
    return this.http.post<ItemColecao>('/api/colecao/itens', dto);
  }

  cadastrarSerieNaColecao(dto: CadastroSerieItemColecao) {
    return this.http.post<ResultadoCadastroSerieItemColecao>('/api/colecao/itens/series', dto);
  }

  buscarItemColecao(id: number) {
    return this.http.get<ItemColecao>(`/api/colecao/itens/${id}`);
  }

  atualizarItemColecao(id: number, dto: CadastroItemColecao) {
    return this.http.put<ItemColecao>(`/api/colecao/itens/${id}`, dto);
  }

  listarItensColecao() {
    return this.http.get<ItemColecao[]>('/api/colecao/itens');
  }

  removerItemColecao(id: number) {
    return this.http.delete<void>(`/api/colecao/itens/${id}`);
  }

  exportarColecao(formato: 'EXCEL' | 'GOOGLE') {
    const params = new HttpParams().set('formato', formato);
    return this.http.get('/api/colecao/itens/exportar', {
      params,
      responseType: 'blob',
    });
  }

  deduplicarEdicoes() {
    return this.http.post<ResultadoDeduplicacaoEdicoes>('/api/edicoes/deduplicar', {});
  }

  deduplicarSeries() {
    return this.http.post<ResultadoDeduplicacaoSeries>('/api/series/deduplicar', {});
  }

  enviarSolicitacaoAmizade(usuarioSolicitadoId: number) {
    return this.http.post<Amizade>('/api/amizades/solicitacoes', { usuarioSolicitadoId });
  }

  listarAmigos() {
    return this.http.get<Amizade[]>('/api/amizades/amigos');
  }

  listarSolicitacoesRecebidas() {
    return this.http.get<Amizade[]>('/api/amizades/solicitacoes/recebidas');
  }

  contarSolicitacoesRecebidas() {
    return this.http.get<{ total: number }>('/api/amizades/solicitacoes/recebidas/total');
  }

  contarAlteracoesEstanteAmigos(desde?: number) {
    let params = new HttpParams();
    if (desde && desde > 0) {
      params = params.set('desde', desde);
    }

    return this.http.get<{ total: number }>('/api/contribuicoes-catalogo/alteracoes-estante-amigos/total', {
      params,
    });
  }

  listarAlteracoesEstanteAmigos(desde?: number) {
    let params = new HttpParams();
    if (desde && desde > 0) {
      params = params.set('desde', desde);
    }

    return this.http.get<ContribuicaoCatalogo[]>('/api/contribuicoes-catalogo/alteracoes-estante-amigos', { params }).pipe(
      map((contribuicoes) => contribuicoes.map((contribuicao) => this.normalizarContribuicao(contribuicao))),
    );
  }

  marcarAlteracaoEstanteComoVisualizada(id: number) {
    return this.http.post<void>(`/api/contribuicoes-catalogo/alteracoes-estante-amigos/${id}/visualizar`, {});
  }

  listarSolicitacoesEnviadas() {
    return this.http.get<Amizade[]>('/api/amizades/solicitacoes/enviadas');
  }

  aceitarSolicitacaoAmizade(id: number) {
    return this.http.post<Amizade>(`/api/amizades/solicitacoes/${id}/aceitar`, {});
  }

  recusarSolicitacaoAmizade(id: number) {
    return this.http.post<Amizade>(`/api/amizades/solicitacoes/${id}/recusar`, {});
  }

  removerAmigo(usuarioId: number) {
    return this.http.delete<void>(`/api/amizades/amigos/${usuarioId}`);
  }

  listarConversasDiretas() {
    return this.http.get<ConversaDireta[]>('/api/mensagens/conversas').pipe(
      map((conversas) => conversas.map((conversa) => this.normalizarConversa(conversa))),
    );
  }

  listarMensagensDiretas(usuarioId: number) {
    return this.http.get<MensagemDireta[]>(`/api/mensagens/usuarios/${usuarioId}`).pipe(
      map((mensagens) => mensagens.map((mensagem) => this.normalizarMensagem(mensagem))),
    );
  }

  enviarMensagemDireta(destinatarioId: number, texto: string) {
    return this.http
      .post<MensagemDireta>('/api/mensagens', { destinatarioId, texto })
      .pipe(map((mensagem) => this.normalizarMensagem(mensagem)));
  }

  contarMensagensNaoLidas() {
    return this.http.get<{ total: number }>('/api/mensagens/nao-lidas/total');
  }

  listarComprasPlanejadas(mes?: number, ano?: number, periodo?: { mesInicio: number; anoInicio: number; mesFim: number; anoFim: number }) {
    let params = new HttpParams();
    if (periodo) {
      params = params
        .set('mesInicio', periodo.mesInicio)
        .set('anoInicio', periodo.anoInicio)
        .set('mesFim', periodo.mesFim)
        .set('anoFim', periodo.anoFim);
    } else if (mes) {
      params = params.set('mes', mes);
    }
    if (!periodo && ano) {
      params = params.set('ano', ano);
    }

    return this.http.get<CompraPlanejada[]>('/api/compras-planejadas', { params });
  }

  cadastrarCompraPlanejada(dto: CadastroCompraPlanejada) {
    return this.http.post<CompraPlanejada>('/api/compras-planejadas', dto);
  }

  atualizarCompraPlanejada(id: number, dto: Omit<CadastroCompraPlanejada, 'edicaoId'>) {
    return this.http.put<CompraPlanejada>(`/api/compras-planejadas/${id}`, dto);
  }

  buscarItemColecaoPorOrigemExterna(fonteExterna: string, idExterno: string) {
    return this.http.get<ItemColecao | null>(`/api/colecao/itens/fontes/${fonteExterna}/itens/${idExterno}`);
  }

  calcularInflacao(valor: number, dataReferencia: string) {
    const params = new HttpParams()
      .set('valor', valor)
      .set('dataReferencia', dataReferencia);

    return this.http.get<CalculoInflacao>('/api/calculadora-inflacao', { params });
  }

  perguntarAoAssistente(pergunta: string) {
    return this.http.post<RespostaAssistente>('/api/assistente/perguntar', { pergunta });
  }

  obterFaqAssistente() {
    return this.http.get<AssistenteFaqBase>('/assets/assistente/faq-assistente-hq-hub.v2.json');
  }

  listarAnuncios() {
    return this.http.get<Anuncio[]>('/api/anuncios');
  }

  listarAnunciosPorUsuario(usuarioId: number) {
    return this.http.get<Anuncio[]>(`/api/anuncios/usuarios/${usuarioId}`);
  }

  listarMeusAnuncios() {
    return this.http.get<Anuncio[]>('/api/anuncios/meus');
  }

  cadastrarAnuncio(dto: CadastroAnuncio) {
    return this.http.post<Anuncio>('/api/anuncios', dto);
  }

  pausarAnuncio(id: number) {
    return this.http.post<Anuncio>(`/api/anuncios/${id}/pausar`, {});
  }

  reativarAnuncio(id: number) {
    return this.http.post<Anuncio>(`/api/anuncios/${id}/reativar`, {});
  }

  encerrarAnuncio(id: number) {
    return this.http.post<Anuncio>(`/api/anuncios/${id}/encerrar`, {});
  }

  obterContatoAnuncio(id: number) {
    return this.http.get<ContatoAnuncio>(`/api/anuncios/${id}/contato`);
  }

  listarPublicacoesRelacionadasPorOrigemExterna(fonteExterna: string, idExterno: string) {
    return this.http.get<PublicacaoRelacionada[]>(
      `/api/publicacoes-relacionadas/fontes/${fonteExterna}/itens/${idExterno}`,
    );
  }

  listarPublicacoesRelacionadasPorEdicao(edicaoId: number) {
    return this.http.get<PublicacaoRelacionada[]>(`/api/publicacoes-relacionadas/edicoes/${edicaoId}`);
  }

  cadastrarHistoria(dto: {
    titulo: string;
    tituloOriginal: string | null;
    descricao: string | null;
    quantidadePaginas: number | null;
    tipo: TipoConteudoEdicao;
    fonteExterna: string | null;
    idExterno: string | null;
    urlOrigem: string | null;
  }) {
    return this.http.post<Historia>('/api/historias', dto);
  }

  cadastrarHistoriasEmLote(edicaoId: number, dto: {
    urlFonte: string | null;
    historias: Array<{
      ordem: number | null;
      titulo: string;
      tituloOriginal: string | null;
      quantidadePaginas: number | null;
      tipo: TipoConteudoEdicao;
      resumo: string | null;
    }>;
  }) {
    return this.http.post<ConteudoEdicao[]>(`/api/edicoes/${edicaoId}/historias/lote`, dto);
  }

  cadastrarConteudoEdicao(dto: {
    edicaoId: number;
    historiaId: number;
    ordem: number;
    tituloUsado: string | null;
    paginaInicio: number | null;
    paginaFim: number | null;
    quantidadePaginas: number | null;
    tipo: TipoConteudoEdicao;
    observacoes: string | null;
  }) {
    return this.http.post<ConteudoEdicao>('/api/conteudos-edicoes', dto);
  }

  listarAnunciosPublicos() {
    return this.http.get<AnuncioPublico[]>('/api/publico/anuncios');
  }

  buscarAnuncioPublico(id: number) {
    return this.http.get<AnuncioPublico>(`/api/publico/anuncios/${id}`);
  }

  obterEstanteCompartilhada(usuarioId: number) {
    return this.http.get<EstanteCompartilhada>(`/api/publico/estantes/${usuarioId}`);
  }

  obterColecaoPublicaDaPostagem(postagemId: number) {
    return this.http.get<PostagemColecaoPublica>(`/api/compartilhar/postagens/${postagemId}/colecao`);
  }

  obterPostagemPublica(postagemId: number) {
    return this.http.get<PostagemPublica>(`/api/compartilhar/postagens/${postagemId}/dados`);
  }

  obterDetalheCatalogoPublico(edicaoId: number) {
    return this.http.get<DetalheCatalogoPublico>(`/api/compartilhar/catalogo/edicoes/${edicaoId}`);
  }

  listarPublicacoesBrasileirasDaOriginalPublica(edicaoId: number) {
    return this.http.get<PublicacoesBrasileirasEdicaoOriginal>(
      `/api/compartilhar/catalogo/edicoes/${edicaoId}/publicacoes-brasileiras`,
    );
  }

  listarPublicacoesBrasileirasComicVine(idEdicao: string, idVolume: string | null, numero: string | null) {
    return this.http.get<PublicacoesBrasileirasEdicaoOriginal | null>(
      '/api/compartilhar/catalogo/comicvine/publicacoes-brasileiras',
      { params: { idEdicao, ...(idVolume ? { idVolume } : {}), ...(numero ? { numero } : {}) } },
    );
  }

  calcularProgressoColecoesComicVine(idVolume: string, numeroAlvo: string) {
    return this.http.get<ProgressoColecoesOriginal>('/api/edicoes-estrangeiras/progresso-colecoes', {
      params: { idVolume, numeroAlvo },
    });
  }

  listarPublicacoesPorHistoriaPublica(historiaId: number) {
    return this.http.get<PublicacaoHistoria[]>(
      `/api/compartilhar/catalogo/historias/${historiaId}/publicacoes`,
    );
  }

  listarHistorias() {
    return this.http.get<HistoriaLeitura[]>('/api/historias-leitura').pipe(
      map((historias) => historias.map((historia) => this.normalizarHistoria(historia))),
    );
  }

  criarHistoria(dto: { texto: string | null; urlImagem: string; tituloHq: string | null }) {
    return this.http.post<HistoriaLeitura>('/api/historias-leitura', dto).pipe(
      map((historia) => this.normalizarHistoria(historia)),
    );
  }

  visualizarHistoria(id: number) {
    return this.http.post<HistoriaLeitura>(`/api/historias-leitura/${id}/visualizacoes`, {}).pipe(
      map((historia) => this.normalizarHistoria(historia)),
    );
  }

  listarVisualizacoesHistoria(id: number) {
    return this.http.get<VisualizacaoHistoriaLeitura[]>(`/api/historias-leitura/${id}/visualizacoes`).pipe(
      map((visualizacoes) => visualizacoes.map((item) => ({
        ...item,
        usuario: this.normalizarUsuario(item.usuario),
      }))),
    );
  }

  curtirHistoria(id: number) {
    return this.http.post<HistoriaLeitura>(`/api/historias-leitura/${id}/curtidas`, {}).pipe(
      map((historia) => this.normalizarHistoria(historia)),
    );
  }

  comentarHistoria(id: number, texto: string) {
    return this.http.post<HistoriaLeitura>(`/api/historias-leitura/${id}/comentarios`, { texto }).pipe(
      map((historia) => this.normalizarHistoria(historia)),
    );
  }

  removerHistoria(id: number) {
    return this.http.delete<void>(`/api/historias-leitura/${id}`);
  }

  listarNotificacoesSociais() {
    return this.http.get<NotificacaoSocial[]>('/api/notificacoes-sociais').pipe(
      map((itens) => itens.map((item) => ({ ...item, autor: this.normalizarUsuario(item.autor) }))),
    );
  }

  contarNotificacoesSociaisNaoLidas() {
    return this.http.get<{ total: number }>('/api/notificacoes-sociais/nao-lidas');
  }

  marcarNotificacoesSociaisComoLidas() {
    return this.http.post<void>('/api/notificacoes-sociais/marcar-lidas', {});
  }

  marcarNotificacaoSocialComoLida(id: number) {
    return this.http.post<void>(`/api/notificacoes-sociais/${id}/marcar-lida`, {});
  }

  baixarInstalador() {
    return this.http.get('/api/instalador', { responseType: 'blob' });
  }

  atualizarHistoria(id: number, dto: {
    titulo: string;
    tituloOriginal: string | null;
    descricao: string | null;
    quantidadePaginas: number | null;
    tipo: TipoConteudoEdicao;
    fonteExterna: string | null;
    idExterno: string | null;
    urlOrigem: string | null;
  }) {
    return this.http.put<Historia>(`/api/historias/${id}`, dto);
  }

  atualizarConteudoEdicao(id: number, dto: {
    ordem: number;
    tituloUsado: string | null;
    paginaInicio: number | null;
    paginaFim: number | null;
    quantidadePaginas: number | null;
    tipo: TipoConteudoEdicao;
    observacoes: string | null;
  }) {
    return this.http.put<ConteudoEdicao>(`/api/conteudos-edicoes/${id}`, dto);
  }

  removerConteudoEdicao(id: number) {
    return this.http.delete<void>(`/api/conteudos-edicoes/${id}`);
  }

  listarConteudosPorEdicao(edicaoId: number) {
    return this.http.get<ConteudoEdicao[]>(`/api/conteudos-edicoes/edicoes/${edicaoId}`);
  }

  cadastrarPublicacaoHistoria(dto: {
    historiaId: number;
    edicaoOriginalId: number;
    edicaoPublicadaId: number;
    status: StatusPublicacaoHistoria;
    tipoPublicacaoHistoria: TipoPublicacaoHistoria;
    fonteInformacao: string | null;
    urlFonteInformacao: string | null;
    tituloUsado: string | null;
    paginasPublicadas: number | null;
    paginasCortadas: number | null;
    fonteExterna: string | null;
    urlOrigem: string | null;
    observacoes: string | null;
  }) {
    return this.http.post<PublicacaoHistoria>('/api/publicacoes-historias', dto);
  }

  listarPublicacoesPorHistoria(historiaId: number) {
    return this.http.get<PublicacaoHistoria[]>(`/api/publicacoes-historias/historias/${historiaId}`);
  }

  listarPublicacoesPorEdicaoPublicada(edicaoId: number) {
    return this.http.get<PublicacaoHistoria[]>(`/api/publicacoes-historias/edicoes-publicadas/${edicaoId}`);
  }

  listarPublicacoesPorEdicaoOriginal(edicaoId: number) {
    return this.http.get<PublicacaoHistoria[]>(`/api/publicacoes-historias/edicoes-originais/${edicaoId}`);
  }

  listarPublicacoesBrasileirasDaOriginal(edicaoId: number) {
    return this.http.get<PublicacoesBrasileirasEdicaoOriginal>(
      `/api/edicoes-estrangeiras/${edicaoId}/publicacoes-brasileiras`,
    );
  }

  removerPublicacaoHistoria(id: number) {
    return this.http.delete<void>(`/api/publicacoes-historias/${id}`);
  }

  listarLinksPorEdicao(edicaoId: number) {
    return this.http.get<LinkEdicao[]>(`/api/links-edicoes/edicoes/${edicaoId}`);
  }

  consultarPrecosLojas(edicaoId: number) {
    return this.http.get<PrecoLoja[]>(`/api/catalogo-publico/edicoes/${edicaoId}/precos`);
  }

  consultarOfertasOmnibusNinja(edicaoId: number) {
    return this.http.get<OfertaOmnibusNinja[]>(`/api/catalogo-publico/edicoes/${edicaoId}/precos/omnibus-ninja`);
  }

  cadastrarLinkEdicao(dto: {
    edicaoId: number;
    tipo: 'AMAZON' | 'COMPRA' | 'REFERENCIA' | 'WIKIPEDIA' | 'GUIA_DOS_QUADRINHOS' | 'OUTRO';
    titulo: string;
    url: string;
    observacoes: string | null;
    preco?: number | null;
    dataCapturacaoPreco?: string | null;
  }) {
    return this.http.post<LinkEdicao>('/api/links-edicoes', dto);
  }

  cruzarEdicoes(edicaoOriginalId: number, edicaoComparadaId: number) {
    const params = new HttpParams()
      .set('edicaoOriginalId', edicaoOriginalId)
      .set('edicaoComparadaId', edicaoComparadaId);

    return this.http.get<CruzamentoEdicao>('/api/cruzamentos-edicoes', { params });
  }

  importarCatalogo(jsonImportacao: unknown, publicarNovidade = true) {
    const params = new HttpParams().set('publicarNovidade', String(publicarNovidade));
    return this.http.post<ResultadoImportacaoCatalogo>('/api/importacoes/catalogo', jsonImportacao, { params });
  }

  analisarConteudoOriginalPanini(urlPanini: string) {
    return this.http.post<PreviaConteudoOriginalPanini>(
      '/api/importacoes/catalogo/panini/conteudo-original/analisar',
      { urlPanini },
    );
  }

  cadastrarConteudoOriginalPanini(dto: {
    edicaoBrasileiraId: number;
    urlPanini: string;
    vinculos: Array<{ edicaoOriginalId: number; referenciaOriginal: string }>;
  }) {
    return this.http.post<ResultadoCadastroConteudoOriginalPanini>(
      '/api/importacoes/catalogo/panini/conteudo-original/cadastrar',
      dto,
    );
  }

  cadastrarEdicaoOriginalPanini(dto: {
    urlPanini: string;
    serie: string;
    anoSerie: number | null;
    numero: string;
  }) {
    return this.http.post<CandidatoEdicaoOriginalPanini>(
      '/api/importacoes/catalogo/panini/conteudo-original/edicoes',
      dto,
    );
  }

  cadastrarEdicoesOriginaisPanini(dto: {
    urlPanini: string;
    referencias: Array<{
      indice: number;
      serie: string;
      anoSerie: number | null;
      numero: string;
      edicaoExistenteId: number | null;
    }>;
  }) {
    return this.http.post<ResultadoCadastroEdicoesOriginaisPanini>(
      '/api/importacoes/catalogo/panini/conteudo-original/edicoes/lote',
      dto,
    );
  }

  cadastrarEdicaoBrasileiraPanini(dto: {
    urlPanini: string;
    serieId: number | null;
    criarNovaSerie: boolean;
    tituloSerie: string | null;
    volumeSerie: number | null;
    numero: string;
    tituloEdicao: string | null;
    descricao: string | null;
    dataPublicacao: string | null;
    codigoBarras: string | null;
    quantidadePaginas: number | null;
    precoCapa: number | null;
    formato: string | null;
  }) {
    return this.http.post<ResultadoCadastroEdicaoBrasileiraPanini>(
      '/api/importacoes/catalogo/panini/edicoes-brasileiras',
      dto,
    );
  }

  enviarCapaImportacao(arquivo: File) {
    const dados = new FormData();
    dados.append('arquivo', arquivo);
    return this.http.post<{ urlImagem: string }>('/api/importacoes/catalogo/capas/upload', dados);
  }

  preencherCapasComicVineImportacao(serieBrasileiraId: number, aposId: number | null) {
    let params = new HttpParams()
      .set('limite', '1')
      .set('serieBrasileiraId', String(serieBrasileiraId));
    if (aposId) {
      params = params.set('aposId', String(aposId));
    }
    return this.http.post<ResultadoBackfillComicVine>(
      '/api/importacoes/catalogo/backfill/comic-vine/originais-guia',
      {},
      { params },
    );
  }

  gerarRascunhoImportacao(dto: GeracaoRascunhoImportacao) {
    return this.http.post<unknown>('/api/importacoes/catalogo/gerar-rascunho', dto);
  }

  iniciarColetaGuia(dto: GeracaoRascunhoImportacao) {
    return this.http.post<ColetaGuia>('/api/importacoes/catalogo/coletas-guia', dto);
  }

  buscarColetaGuia(id: string) {
    return this.http.get<ColetaGuia>(`/api/importacoes/catalogo/coletas-guia/${id}`);
  }

  processarColetaGuia(id: string) {
    return this.http.post<ColetaGuia>(`/api/importacoes/catalogo/coletas-guia/${id}/processar`, {});
  }

  retomarColetaGuia(id: string) {
    return this.http.post<ColetaGuia>(`/api/importacoes/catalogo/coletas-guia/${id}/retomar`, {});
  }

  buscarSeriesGcd(busca: string) {
    return this.http.get<SerieGcd[]>('/api/importacoes/catalogo/gcd/series', {
      params: new HttpParams().set('busca', busca),
    });
  }

  iniciarColetaGcd(dto: GeracaoRascunhoGcd) {
    return this.http.post<ColetaGuia>('/api/importacoes/catalogo/coletas-gcd', dto);
  }

  buscarColetaGcd(id: string) {
    return this.http.get<ColetaGuia>(`/api/importacoes/catalogo/coletas-gcd/${id}`);
  }

  processarColetaGcd(id: string) {
    return this.http.post<ColetaGuia>(`/api/importacoes/catalogo/coletas-gcd/${id}/processar`, {});
  }

  retomarColetaGcd(id: string) {
    return this.http.post<ColetaGuia>(`/api/importacoes/catalogo/coletas-gcd/${id}/retomar`, {});
  }

  pausarColetaGcd(id: string) {
    return this.http.post<ColetaGuia>(`/api/importacoes/catalogo/coletas-gcd/${id}/pausar`, {});
  }

  finalizarColetaGcdParcial(id: string) {
    return this.http.post<ColetaGuia>(`/api/importacoes/catalogo/coletas-gcd/${id}/finalizar-parcial`, {});
  }

  cadastrarContribuicaoCatalogo(dto: {
    edicaoId: number;
    tipo: TipoContribuicaoCatalogo;
    urlCapaSugerida: string | null;
    edicaoDestinoId: number | null;
    tipoPublicacaoRelacionada: string | null;
    fonteExterna: string | null;
    urlFonte: string | null;
    dadosSugeridosJson: string | null;
    observacoes: string | null;
  }) {
    return this.http
      .post<ContribuicaoCatalogo>('/api/contribuicoes-catalogo', dto)
      .pipe(map((contribuicao) => this.normalizarContribuicao(contribuicao)));
  }

  listarContribuicoesPendentes() {
    return this.http.get<ContribuicaoCatalogo[]>('/api/contribuicoes-catalogo/pendentes').pipe(
      map((contribuicoes) => contribuicoes.map((contribuicao) => this.normalizarContribuicao(contribuicao))),
    );
  }

  contarContribuicoesPendentes() {
    return this.http.get<{ total: number }>('/api/contribuicoes-catalogo/pendentes/total');
  }

  aprovarContribuicaoCatalogo(id: number, mensagemRevisao: string | null) {
    return this.http
      .post<ContribuicaoCatalogo>(`/api/contribuicoes-catalogo/${id}/aprovar`, { mensagemRevisao })
      .pipe(map((contribuicao) => this.normalizarContribuicao(contribuicao)));
  }

  recusarContribuicaoCatalogo(id: number, mensagemRevisao: string | null) {
    return this.http
      .post<ContribuicaoCatalogo>(`/api/contribuicoes-catalogo/${id}/recusar`, { mensagemRevisao })
      .pipe(map((contribuicao) => this.normalizarContribuicao(contribuicao)));
  }

  private normalizarUrlMidia(url: string | null | undefined): string | null {
    return normalizarUrlMidia(url);
  }

  private normalizarUsuario(usuario: Usuario): Usuario {
    return {
      ...usuario,
      fotoPerfilUrl: this.normalizarUrlMidia(usuario.fotoPerfilUrl),
      fotoPerfilThumbnailUrl: this.normalizarUrlMidia(usuario.fotoPerfilThumbnailUrl),
      capaPerfilUrl: this.normalizarUrlMidia(usuario.capaPerfilUrl),
    };
  }

  private normalizarImagem(imagem: ImagemFeed): ImagemFeed {
    return {
      ...imagem,
      urlImagem: this.normalizarUrlMidia(imagem.urlImagem) || imagem.urlImagem,
      urlThumbnail: this.normalizarUrlMidia(imagem.urlThumbnail) || imagem.urlThumbnail,
    };
  }

  private normalizarPostagem(postagem: PostagemFeed): PostagemFeed {
    return {
      ...postagem,
      usuario: this.normalizarUsuario(postagem.usuario),
      urlImagem: this.normalizarUrlMidia(postagem.urlImagem),
      atividadeEstante: postagem.atividadeEstante
        ? {
            ...postagem.atividadeEstante,
            edicoes: (postagem.atividadeEstante.edicoes || []).map((edicao) => ({
              ...edicao,
              urlCapa: this.normalizarUrlMidia(edicao.urlCapa),
            })),
          }
        : null,
      imagens: (postagem.imagens || []).map((imagem) => this.normalizarImagem(imagem)),
      colecaoDestaque: postagem.colecaoDestaque
        ? {
            ...postagem.colecaoDestaque,
            urlCapa: this.normalizarUrlMidia(postagem.colecaoDestaque.urlCapa),
          }
        : null,
      catalogoDestaque: postagem.catalogoDestaque
        ? {
            ...postagem.catalogoDestaque,
            urlCapa: this.normalizarUrlMidia(postagem.catalogoDestaque.urlCapa),
          }
        : null,
      lancamento: postagem.lancamento
        ? { ...postagem.lancamento, urlCapa: this.normalizarUrlMidia(postagem.lancamento.urlCapa) }
        : null,
      relatedVideos: postagem.relatedVideos || [],
      partnerChannel: postagem.partnerChannel || null,
      fixada: postagem.fixada || false,
      comentarios: (postagem.comentarios || []).map((comentario) => ({
        ...comentario,
        usuario: this.normalizarUsuario(comentario.usuario),
        totalCurtidas: comentario.totalCurtidas || 0,
        curtidaPeloUsuario: comentario.curtidaPeloUsuario || false,
      })),
    };
  }

  criarVinculosEditoriaisConfirmados(limite = 25) {
    const params = new HttpParams().set('limite', String(limite));
    return this.http.post<ResultadoVinculosEditoriais>(
      '/api/importacoes/catalogo/backfill/vinculos-editoriais-confirmados',
      {},
      { params },
    );
  }

  analisarProdutoMythos(urlMythos: string) {
    return this.http.post<PreviaProdutoMythos>('/api/importacoes/catalogo/mythos/edicoes/analisar', { urlMythos });
  }

  analisarProdutoPipoca(urlMythos: string) {
    return this.http.post<PreviaProdutoMythos>('/api/importacoes/catalogo/pipoca-nanquim/edicoes/analisar', { urlMythos });
  }

  cadastrarEdicaoBrasileiraMythos(dto: {
    urlMythos: string; serieId: number | null; criarNovaSerie: boolean; tituloSerie: string | null; volumeSerie: number | null;
    numero: string; tituloEdicao: string | null; descricao: string | null; dataPublicacao: string | null;
    codigoBarras: string | null; quantidadePaginas: number | null; precoCapa: number | null; formato: string | null;
  }) {
    return this.http.post<ResultadoCadastroEdicaoBrasileiraMythos>('/api/importacoes/catalogo/mythos/edicoes', dto);
  }

  cadastrarEdicaoBrasileiraPipoca(dto: {
    urlMythos: string; serieId: number | null; criarNovaSerie: boolean; tituloSerie: string | null; volumeSerie: number | null;
    numero: string; tituloEdicao: string | null; descricao: string | null; dataPublicacao: string | null;
    codigoBarras: string | null; quantidadePaginas: number | null; precoCapa: number | null; formato: string | null;
  }) {
    return this.http.post<ResultadoCadastroEdicaoBrasileiraMythos>('/api/importacoes/catalogo/pipoca-nanquim/edicoes', dto);
  }

  private normalizarHistoria(historia: HistoriaLeitura): HistoriaLeitura {
    return {
      ...historia,
      usuario: this.normalizarUsuario(historia.usuario),
      comentarios: (historia.comentarios || []).map((comentario) => ({
        ...comentario,
        usuario: this.normalizarUsuario(comentario.usuario),
      })),
      urlImagem: this.normalizarUrlMidia(historia.urlImagem) || historia.urlImagem,
    };
  }

  private normalizarContribuicao(contribuicao: ContribuicaoCatalogo): ContribuicaoCatalogo {
    return {
      ...contribuicao,
      usuario: this.normalizarUsuario(contribuicao.usuario),
      revisor: contribuicao.revisor ? this.normalizarUsuario(contribuicao.revisor) : null,
    };
  }

  private normalizarInteracaoSocial(interacao: InteracaoSocialColecao): InteracaoSocialColecao {
    return {
      ...interacao,
      comentarios: (interacao.comentarios || []).map((comentario) => ({
        ...comentario,
        usuario: this.normalizarUsuario(comentario.usuario),
      })),
    };
  }

  private normalizarInteracaoItem(interacao: InteracaoItemColecao): InteracaoItemColecao {
    return {
      ...this.normalizarInteracaoSocial(interacao),
      itemColecaoId: interacao.itemColecaoId,
    };
  }

  private normalizarInteracoesColecao(interacoes: InteracoesColecaoUsuario): InteracoesColecaoUsuario {
    return {
      ...interacoes,
      colecao: this.normalizarInteracaoSocial(interacoes.colecao),
      itens: (interacoes.itens || []).map((item) => this.normalizarInteracaoItem(item)),
    };
  }

  private normalizarMensagem(mensagem: MensagemDireta): MensagemDireta {
    return {
      ...mensagem,
      remetente: this.normalizarUsuario(mensagem.remetente),
      destinatario: this.normalizarUsuario(mensagem.destinatario),
    };
  }

  private normalizarConversa(conversa: ConversaDireta): ConversaDireta {
    return {
      ...conversa,
      usuario: this.normalizarUsuario(conversa.usuario),
      ultimaMensagem: this.normalizarMensagem(conversa.ultimaMensagem),
    };
  }
}
