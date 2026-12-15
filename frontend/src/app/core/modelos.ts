export interface PaginaResposta<T> {
  itens: T[];
  pagina: number;
  tamanho: number;
  totalItens: number;
  totalPaginas: number;
}

export interface UsuarioAutenticado {
  id: number;
  nome: string;
  email: string;
  perfil: 'USUARIO' | 'COLABORADOR' | 'ADMINISTRADOR';
  bio: string | null;
  fotoPerfilUrl: string | null;
  fotoPerfilThumbnailUrl: string | null;
  capaPerfilUrl: string | null;
  token: string;
  refreshToken?: string;
  tipoToken: string;
  expiraEm: number;
  mensagem: string;
}

export interface Usuario {
  id: number;
  nome: string;
  email: string;
  perfil: 'USUARIO' | 'COLABORADOR' | 'ADMINISTRADOR';
  bio: string | null;
  fotoPerfilUrl: string | null;
  fotoPerfilThumbnailUrl: string | null;
  capaPerfilUrl: string | null;
  dataCriacao: string;
  dataAtualizacao: string;
}

export interface ColecaoResumo {
  totalItens: number;
  totalSeries: number;
  totalEditoras: number;
  valorTotalPago: number;
}

export interface ConfiguracaoColecao {
  id: number;
  visibilidadeColecao: 'PRIVADA' | 'AMIGOS' | 'PUBLICA';
  visibilidadeAtividades: 'PRIVADA' | 'AMIGOS' | 'PUBLICA';
  exibirValorColecao: boolean;
  dataCriacao: string;
  dataAtualizacao: string;
}

export interface ColecaoCompartilhada {
  usuario: Usuario;
  visibilidadeColecao: 'PRIVADA' | 'AMIGOS' | 'PUBLICA';
  exibirValorColecao: boolean;
  itens: ItemColecao[];
}

export interface EditoraResumo {
  id: number;
  nome: string;
}

export interface SerieResumo {
  id: number;
  titulo: string;
  volume: number | null;
  editora: EditoraResumo | null;
}

export interface Serie {
  id: number;
  titulo: string;
  descricao: string | null;
  anoInicio: number | null;
  anoFim: number | null;
  volume: number | null;
  ordemCronologica: number | null;
  fonteExterna: string | null;
  idExterno: string | null;
  urlOrigem: string | null;
  editora: EditoraResumo | null;
}

export interface Edicao {
  id: number;
  numero: string;
  titulo: string | null;
  descricao: string | null;
  descricaoOriginal: string | null;
  descricaoPortugues: string | null;
  descricaoExibicao: string | null;
  nomeVolume: string | null;
  dataCobertura: string | null;
  dataDisponibilidadeLoja: string | null;
  dataPublicacao: string | null;
  urlCapa: string | null;
  codigoBarras: string | null;
  quantidadePaginas: number | null;
  precoCapa: number | null;
  formato: string | null;
  fonteExterna: string | null;
  idExterno: string | null;
  urlOrigem: string | null;
  urlComicVine: string | null;
  idComicVine: string | null;
  serie: SerieResumo | null;
  tipoSerie?: 'BRASILEIRA' | 'ESTRANGEIRA';
}

export type StatusCapaEdicao = 'PENDENTE' | 'APROVADA' | 'REJEITADA';
export type OrigemCapaEdicao = 'COMIC_VINE' | 'UPLOAD_MANUAL' | 'URL_MANUAL' | 'IMPORTACAO_JSON';

export interface CapaEdicao {
  id: number;
  edicaoId: number;
  urlImagem: string;
  publicIdCloudinary: string | null;
  enviadoPorUsuarioId: number | null;
  enviadoPorNome: string | null;
  status: StatusCapaEdicao;
  origem: OrigemCapaEdicao;
  observacao: string | null;
  dataEnvio: string;
  dataAprovacao: string | null;
  aprovadoPorUsuarioId: number | null;
  aprovadoPorNome: string | null;
}

export interface ResultadoImportacaoCapas {
  total: number;
  sucessos: number;
  erros: number;
  itens: Array<{
    idEdicao: number | null;
    urlImagem: string | null;
    sucesso: boolean;
    mensagem: string;
    capa: CapaEdicao | null;
  }>;
}

export interface CandidatoEdicaoOriginalPanini {
  id: number;
  serie: string;
  numero: string;
  anoInicio: number | null;
  editora: string;
  urlCapa: string | null;
}

export interface ReferenciaConteudoOriginalPanini {
  indice: number;
  textoOriginal: string;
  serie: string | null;
  anoSerie: number | null;
  numero: string | null;
  complemento: string | null;
  statusResolucao: 'ENCONTRADA' | 'AMBIGUA' | 'NAO_ENCONTRADA' | 'NAO_INTERPRETADA';
  candidatos: CandidatoEdicaoOriginalPanini[];
}

export interface PreviaConteudoOriginalPanini {
  urlPanini: string;
  tituloProduto: string | null;
  conteudoOriginalBruto: string | null;
  referencias: ReferenciaConteudoOriginalPanini[];
  produto: {
    tituloSerieSugerido: string | null;
    numeroSugerido: string | null;
    numeroAlternativo: string | null;
    descricao: string | null;
    urlCapa: string | null;
    sku: string | null;
    isbn: string | null;
    preco: number | null;
    dataDisponibilidade: string | null;
    quantidadePaginas: number | null;
    formato: string | null;
    classificacaoEtaria: string | null;
    categoria: string | null;
    marca: string | null;
    autores: string[];
  } | null;
}

export interface ResultadoCadastroEdicaoBrasileiraPanini {
  edicao: Edicao;
  criada: boolean;
  capaArmazenada: boolean;
  avisos: string[];
}

export interface PreviaProdutoMythos {
  urlMythos: string;
  tituloProduto: string | null;
  produto: {
    tituloSerieSugerido: string | null;
    numeroSugerido: string | null;
    descricao: string | null;
    urlCapa: string | null;
    sku: string | null;
    codigoBarras: string | null;
    preco: number | null;
    quantidadePaginas: number | null;
    formato: string | null;
    marca: string | null;
  } | null;
}

export interface ResultadoCadastroEdicaoBrasileiraMythos {
  edicao: Edicao;
  criada: boolean;
  capaArmazenada: boolean;
  avisos: string[];
}

export interface ResultadoCadastroConteudoOriginalPanini {
  cadastrados: number;
  jaExistentes: number;
}

export interface ResultadoCadastroEdicoesOriginaisPanini {
  resultados: Array<{
    indice: number;
    candidato: CandidatoEdicaoOriginalPanini | null;
    erro: string | null;
  }>;
}

export interface LinkEdicao {
  id: number;
  edicaoId: number;
  tipo: 'AMAZON' | 'COMPRA' | 'REFERENCIA' | 'WIKIPEDIA' | 'GUIA_DOS_QUADRINHOS' | 'OUTRO';
  titulo: string;
  url: string;
  observacoes: string | null;
  preco: number | null;
  dataCapturacaoPreco: string | null;
  dataCriacao: string;
  dataAtualizacao: string;
}

export interface ResultadoPesquisaCatalogo {
  id: number | null;
  edicaoEstrangeira?: boolean;
  idExterno: string | null;
  fonte: 'HQ_HUB' | 'COMIC_VINE';
  titulo: string | null;
  numero: string | null;
  nomeVolume: string | null;
  serieVolume: number | null;
  urlCapa: string | null;
  dataPublicacao: string | null;
  jaCadastrada: boolean;
  urlOrigem: string | null;
}

export interface VolumeComicVine {
  idExterno: string;
  titulo: string;
  editora: string | null;
  anoInicio: number | null;
  quantidadeEdicoes: number | null;
  descricao: string | null;
  urlOrigem: string | null;
  urlImagem: string | null;
}

export interface CreditoComicVine {
  idExterno: string | null;
  nome: string | null;
  papel: string | null;
  urlOrigem: string | null;
}

export interface PessoaComicVine {
  idExterno: string;
  nome: string | null;
  descricao: string | null;
  descricaoOriginal: string | null;
  dataNascimento: string | null;
  pais: string | null;
  genero: string | null;
  aliases: string | null;
  urlOrigem: string | null;
  urlImagem: string | null;
}

export interface EdicaoComicVine {
  idExterno: string;
  numero: string | null;
  titulo: string | null;
  nomeVolume: string | null;
  editora: string | null;
  idVolume: string | null;
  dataCapa: string | null;
  dataVenda: string | null;
  descricao: string | null;
  descricaoOriginal: string | null;
  descricaoPortugues: string | null;
  descricaoExibicao: string | null;
  urlOrigem: string | null;
  urlImagem: string | null;
  creditos: CreditoComicVine[];
  personagens: string[];
  conteudos: string[];
}

export interface ItemColecao {
  id: number;
  edicao: Edicao;
  estadoConservacao: string;
  dataAquisicao: string | null;
  precoPago: number | null;
  statusLeitura: string;
  observacoes: string | null;
  dataCriacao: string;
  dataAtualizacao: string;
}

export interface CadastroItemColecao {
  edicaoId: number;
  estadoConservacao: string;
  dataAquisicao: string | null;
  precoPago: number | null;
  statusLeitura: string;
  observacoes: string | null;
  suprimirRevisaoCatalogo?: boolean;
}

export interface CadastroSerieItemColecao {
  serieId: number;
  estadoConservacao: string;
  dataAquisicao: string | null;
  precoPago: number | null;
  statusLeitura: string;
  observacoes: string | null;
}

export interface ResultadoCadastroSerieItemColecao {
  serieId: number;
  tituloSerie: string;
  totalEdicoes: number;
  adicionadas: number;
  jaExistentes: number;
}

export interface EstanteEdicao {
  itemColecaoId: number;
  edicaoId: number;
  numero: string;
  titulo: string | null;
  urlCapa: string | null;
  estadoConservacao: string;
  statusLeitura: string;
  dataAquisicao: string | null;
  precoPago: number | null;
}

export interface EstanteSerie {
  serieId: number;
  titulo: string;
  volume: number | null;
  edicoes: EstanteEdicao[];
}

export interface EstanteEditora {
  editoraId: number;
  nome: string;
  series: EstanteSerie[];
}

export interface EstanteCompartilhada {
  usuarioId: number;
  nome: string;
  editoras: Array<{
    nome: string;
    series: Array<{
      titulo: string;
      volume: number | null;
      edicoes: Array<{
        id: number;
        numero: string;
        titulo: string | null;
        urlCapa: string | null;
        statusLeitura: string;
      }>;
    }>;
  }>;
}

export interface GrupoDuplicidadeEdicao {
  chave: string;
  edicaoMantida: Edicao;
  edicoesDescartadas: Edicao[];
  pontuacaoMantida: number;
}

export interface ResultadoDeduplicacaoEdicoes {
  gruposAnalisados: number;
  gruposMesclados: number;
  edicoesRemovidas: number;
  referenciasAtualizadas: number;
  grupos: GrupoDuplicidadeEdicao[];
}

export interface GrupoDuplicidadeSerie {
  chave: string;
  serieMantida: Serie;
  seriesDescartadas: Serie[];
  pontuacaoMantida: number;
}

export interface ResultadoDeduplicacaoSeries {
  gruposAnalisados: number;
  gruposMesclados: number;
  seriesRemovidas: number;
  edicoesMescladas: number;
  referenciasAtualizadas: number;
  grupos: GrupoDuplicidadeSerie[];
}

export interface CompraPlanejada {
  id: number;
  edicao: Edicao;
  mes: number;
  ano: number;
  status: string;
  prioridade: string;
  precoEstimado: number | null;
  linkCompra: string | null;
  observacoes: string | null;
}

export type TipoAnuncio = 'VENDA' | 'TROCA' | 'VENDA_E_TROCA';
export type StatusAnuncio = 'ATIVO' | 'PAUSADO' | 'ENCERRADO' | 'REMOVIDO';
export type EstadoConservacao = 'NOVO' | 'EXCELENTE' | 'MUITO_BOM' | 'BOM' | 'REGULAR' | 'RUIM';

export interface Anuncio {
  id: number;
  edicaoId: number;
  tituloEdicao: string;
  nomeAnunciante: string;
  anunciante: Usuario;
  itemColecao: ItemColecao;
  tipoAnuncio: TipoAnuncio;
  preco: number | null;
  estadoConservacao: EstadoConservacao;
  descricao: string | null;
  cidade: string | null;
  estado: string | null;
  exibirWhatsapp: boolean;
  contatoWhatsapp: string | null;
  linkContatoWhatsapp: string | null;
  status: StatusAnuncio;
  avisoResponsabilidade: string;
  dataCriacao: string;
  dataAtualizacao: string;
}

export interface AnuncioPublico {
  id: number;
  tituloEdicao: string;
  urlCapa: string | null;
  urlFotoExemplar: string | null;
  nomeAnunciante: string;
  tipoAnuncio: TipoAnuncio;
  preco: number | null;
  estadoConservacao: EstadoConservacao;
  descricao: string | null;
  cidade: string | null;
  estado: string | null;
  linkContatoWhatsapp: string | null;
  dataCriacao: string;
}

export interface PrecoLoja {
  linkId: number;
  loja: string;
  url: string;
  preco: number | null;
  consultadoEm: string;
  percentualEconomia?: number | null;
  disponibilidade?: string | null;
  vendedor?: string | null;
  tipoOferta?: string | null;
  acessoRestrito?: string | null;
}

export interface OfertaOmnibusNinja {
  loja: string;
  url: string;
  preco: number;
  disponibilidade: string | null;
  atualizadoEm: string | null;
  urlFonte: string;
}

export interface EstatisticasCatalogo {
  totalTitulos: number;
  totalEdicoes: number;
}

export interface CadastroAnuncio {
  itemColecaoId: number;
  tipoAnuncio: TipoAnuncio;
  preco: number | null;
  estadoConservacao: EstadoConservacao;
  descricao: string | null;
  cidade: string | null;
  estado: string | null;
  contatoWhatsapp: string | null;
  exibirWhatsapp: boolean;
}

export interface ContatoAnuncio {
  anuncioId: number;
  contatoWhatsapp: string;
  mensagem: string;
  linkWhatsapp: string;
  avisoResponsabilidade: string;
}

export interface CadastroCompraPlanejada {
  edicaoId: number;
  mes: number;
  ano: number;
  prioridade: string;
  status: string;
  precoEstimado: number | null;
  linkCompra: string | null;
  observacoes: string | null;
}

export interface CalculoInflacao {
  valorOriginal: number;
  valorCorrigido: number;
  fatorCorrecao: number;
  percentualAcumulado: number;
  dataReferencia: string;
  dataCalculo: string;
  indice: string;
  observacao: string;
}

export interface RespostaAssistente {
  resposta: string;
  origem: string;
  dados: unknown;
}

export interface AssistenteFaqItem {
  id: string;
  intencao: string;
  modulo: string;
  pergunta: string;
  variacoes: string[];
  resposta: string;
  tags: string[];
  acaoSugerida: string;
}

export interface AssistenteFaqBase {
  schemaVersion: string;
  idioma: string;
  geradoEm: string;
  descricao: string;
  itens: AssistenteFaqItem[];
}

export interface PublicacaoRelacionada {
  id: number | null;
  edicaoOrigem: Edicao;
  edicaoDestino: Edicao;
  tipo: string;
  fonteExterna: string | null;
  urlOrigem: string | null;
  observacoes: string | null;
  dataCriacao: string | null;
  dataAtualizacao: string | null;
}

export type TipoConteudoEdicao =
  | 'HISTORIA'
  | 'POSTER'
  | 'GALERIA'
  | 'MATERIAL_EDITORIAL'
  | 'EXTRA'
  | 'CAPA'
  | 'PINUP'
  | 'EDITORIAL'
  | 'CHECKLIST'
  | 'ENTREVISTA'
  | 'MATERIA'
  | 'PROPAGANDA'
  | 'OUTRO';

export type StatusPublicacaoHistoria = 'COMPLETA' | 'PARCIAL' | 'CORTADA' | 'ADAPTADA' | 'DESCONHECIDA';
export type TipoPublicacaoHistoria = 'ORIGINAL' | 'REPUBLICACAO' | 'PUBLICACAO_BRASILEIRA' | 'PUBLICACAO_ESTRANGEIRA';

export interface Historia {
  id: number;
  titulo: string;
  tituloOriginal: string | null;
  tituloPortugues: string | null;
  tituloExibicao: string | null;
  descricao: string | null;
  descricaoOriginal: string | null;
  descricaoPortugues: string | null;
  descricaoExibicao: string | null;
  quantidadePaginas: number | null;
  tipo: TipoConteudoEdicao;
  fonteExterna: string | null;
  idExterno: string | null;
  urlOrigem: string | null;
  dataCriacao: string;
  dataAtualizacao: string;
}

export interface ConteudoEdicao {
  id: number;
  edicao: Edicao;
  historia: Historia;
  ordem: number;
  tituloUsado: string | null;
  paginaInicio: number | null;
  paginaFim: number | null;
  quantidadePaginas: number | null;
  tipo: TipoConteudoEdicao;
  observacoes: string | null;
  dataCriacao: string;
  dataAtualizacao: string;
}

export interface PublicacaoHistoria {
  id: number;
  historia: Historia;
  edicaoOriginal: Edicao;
  edicaoPublicada: Edicao;
  status: StatusPublicacaoHistoria;
  tipoPublicacaoHistoria: TipoPublicacaoHistoria;
  fonteInformacao: string | null;
  urlFonteInformacao: string | null;
  statusValidacao: string | null;
  tituloUsado: string | null;
  paginasPublicadas: number | null;
  paginasCortadas: number | null;
  fonteExterna: string | null;
  urlOrigem: string | null;
  observacoes: string | null;
  dataCriacao: string;
  dataAtualizacao: string;
}

export interface CruzamentoEdicao {
  edicaoOriginal: Edicao;
  edicaoComparada: Edicao;
  conteudosOriginais: ConteudoEdicao[];
  historiasIncluidas: PublicacaoHistoria[];
  conteudosFora: ConteudoEdicao[];
  totalConteudosOriginais: number;
  totalHistoriasIncluidas: number;
  totalConteudosFora: number;
}

export type TipoContribuicaoCatalogo =
  | 'CAPA_EDICAO'
  | 'DADOS_EDICAO'
  | 'PUBLICACAO_BRASILEIRA'
  | 'LINK_GUIA_DOS_QUADRINHOS'
  | 'OUTRA_INFORMACAO';

export type StatusContribuicaoCatalogo = 'PENDENTE' | 'APROVADA' | 'APLICADA' | 'RECUSADA';

export interface ContribuicaoCatalogo {
  id: number;
  usuario: Usuario;
  edicao: Edicao;
  tipo: TipoContribuicaoCatalogo;
  status: StatusContribuicaoCatalogo;
  urlCapaSugerida: string | null;
  edicaoDestinoId: number | null;
  tipoPublicacaoRelacionada: string | null;
  fonteExterna: string | null;
  urlFonte: string | null;
  dadosSugeridosJson: string | null;
  observacoes: string | null;
  mensagemRevisao: string | null;
  revisor: Usuario | null;
  dataRevisao: string | null;
  dataCriacao: string;
  dataAtualizacao: string;
}

export interface ResultadoImportacaoCatalogo {
  serieId: number;
  serieTitulo: string;
  editorasCriadas: number;
  seriesCriadas: number;
  edicoesCriadas: number;
  edicoesAtualizadas: number;
  historiasCriadas: number;
  conteudosCriados: number;
  publicacoesCriadas: number;
  itensReaproveitados: number;
  avisos: string[];
}

export interface ResultadoBackfillComicVine {
  processadas: number;
  atualizadas: number;
  semCorrespondencia: number;
  falhas: number;
  proximoCursor: number | null;
  possuiMais: boolean;
  avisos: string[];
}

export interface ResultadoVinculosEditoriais {
  processadas: number;
  vinculadas: number;
  jaVinculadas: number;
  semVinculoConfirmado: number;
  falhas: number;
  possuiMais: boolean;
  avisos: string[];
}

export interface GeracaoRascunhoImportacao {
  urlGuia: string;
  urlPaniniInicial: string | null;
  quantidade: number | null;
  tituloSerie: string;
  fase: string | null;
  editora: string;
  volume: number | null;
}

export interface ColetaGuia {
  id: string;
  status: 'PRONTA' | 'PROCESSANDO' | 'AGUARDANDO' | 'PAUSADA' | 'CONCLUIDA';
  totalPaginas: number;
  paginasProcessadas: number;
  proximaExecucao: string | null;
  segundosAteProximaExecucao: number;
  mensagem: string;
  avisos: string[];
  resultado: unknown | null;
}

export interface SerieGcd {
  apiUrl: string;
  nome: string;
  pais: string | null;
  idioma: string | null;
  anoInicio: number | null;
  anoFim: number | null;
  totalEdicoes: number;
  editora: string | null;
}

export interface GeracaoRascunhoGcd {
  apiUrlSerie: string;
  tituloSerie: string;
  editora: string | null;
  volume: number | null;
  inicio: number | null;
  quantidade: number | null;
}

export interface Amizade {
  id: number;
  solicitante: Usuario;
  solicitado: Usuario;
  status: string;
  dataSolicitacao: string;
  dataResposta: string | null;
}

export interface ComentarioFeed {
  id: number;
  usuario: Usuario;
  texto: string;
  dataCriacao: string;
  totalCurtidas: number;
  curtidaPeloUsuario: boolean;
}

export interface ComentarioColecao {
  id: number;
  usuario: Usuario;
  texto: string;
  dataCriacao: string;
}

export interface InteracaoSocialColecao {
  totalCurtidas: number;
  curtidaPeloUsuario: boolean;
  comentarios: ComentarioColecao[];
}

export interface InteracaoItemColecao extends InteracaoSocialColecao {
  itemColecaoId: number;
}

export interface InteracoesColecaoUsuario {
  usuarioId: number;
  colecao: InteracaoSocialColecao;
  itens: InteracaoItemColecao[];
}

export interface ImagemFeed {
  urlImagem: string;
  urlThumbnail: string;
  nomeArquivo: string;
  tipoMime: string;
  tamanhoBytes: number;
  largura: number | null;
  altura: number | null;
  ordem: number | null;
}

export interface ColecaoFeed {
  itemColecaoId: number;
  serieId: number;
  titulo: string;
  editora: string;
  quantidadeEdicoes: number;
  urlCapa: string | null;
  concluida: boolean;
}

export interface CatalogoFeed {
  serieId: number;
  titulo: string;
  editora: string;
  quantidadeEdicoes: number;
  urlCapa: string | null;
}

export interface RelatedVideo {
  id: string;
  title: string;
  url: string;
  thumbnail?: string | null;
  channelName?: string | null;
  durationSeconds?: number | null;
  viewCount?: number | null;
}

export interface RelatedVideoInput {
  title: string;
  url: string;
  thumbnail?: string | null;
  channelName?: string | null;
  durationSeconds?: number | null;
  viewCount?: number | null;
}

export interface PartnerChannel {
  name: string | null;
  url: string;
  thumbnail?: string | null;
}

export interface PostagemFeed {
  id: number;
  usuario: Usuario;
  conteudo: string;
  urlImagem: string | null;
  atividadeEstante: {
    tipo: 'ADICIONOU_COLECAO' | 'MARCOU_COMO_LIDA' | 'ADICIONOU_LISTA_DESEJOS';
    quantidade: number;
    edicoes: Array<{ edicaoId: number | null; titulo: string; urlCapa: string | null }>;
  } | null;
  imagens: ImagemFeed[];
  colecaoDestaque: ColecaoFeed | null;
  catalogoDestaque: CatalogoFeed | null;
  lancamento?: LancamentoFeed | null;
  relatedVideos: RelatedVideo[];
  partnerChannel: PartnerChannel | null;
  fixada: boolean;
  totalCurtidas: number;
  curtidaPeloUsuario: boolean;
  comentarios: ComentarioFeed[];
  dataCriacao: string;
  dataAtualizacao: string;
}

export interface LancamentoFeed {
  edicaoId: number;
  serieId: number;
  titulo: string;
  numero: string;
  editora: string;
  urlCapa: string | null;
  dataLancamento: string | null;
  precoCapa: number | null;
}

export interface HistoriaLeitura {
  id: number;
  usuario: Usuario;
  texto: string | null;
  urlImagem: string;
  tituloHq: string | null;
  visualizada: boolean;
  totalVisualizacoes: number;
  totalCurtidas: number;
  curtidaPeloUsuario: boolean;
  comentarios: ComentarioHistoriaLeitura[];
  dataCriacao: string;
  dataExpiracao: string;
}

export interface ComentarioHistoriaLeitura {
  id: number;
  usuario: Usuario;
  texto: string;
  dataCriacao: string;
}

export interface VisualizacaoHistoriaLeitura {
  usuario: Usuario;
  dataVisualizacao: string;
}

export interface NotificacaoSocial {
  id: number;
  tipo: 'SISTEMA' | 'NOVA_POSTAGEM_ADMIN' | 'NOVA_POSTAGEM_AMIGO' | 'CURTIDA_POSTAGEM' | 'COMENTARIO_POSTAGEM' | 'CURTIDA_COMENTARIO' | 'CURTIDA_HISTORIA' | 'COMENTARIO_HISTORIA';
  autor: Usuario;
  postagemId: number | null;
  mensagem: string;
  lida: boolean;
  dataCriacao: string;
}

export interface HistoriaPublicacaoBrasil {
  id: number;
  titulo: string;
  presente: boolean;
}

export interface PublicacaoBrasileiraResumo {
  id: number;
  titulo: string;
  numero: string;
  volume: number | null;
  editora: string;
  ano: number | null;
  colecao: string | null;
  capa: string | null;
  primeiraPublicacao: boolean;
  publicacaoCompleta: boolean | null;
  naEstante: boolean;
  quantidadeHistorias: number;
  historias: HistoriaPublicacaoBrasil[];
}

export interface PublicacoesBrasileirasEdicaoOriginal {
  edicaoEstrangeira: {
    id: number;
    titulo: string;
    numero: string;
    volume: number | null;
    editora: string;
    ano: number | null;
    pais: string | null;
    capa: string | null;
  };
  totalPublicacoes: number;
  totalHistoriasOriginais: number;
  publicacoes: PublicacaoBrasileiraResumo[];
}

export interface ProgressoColecoesOriginal {
  idVolumeComicVine: string;
  numeroAlvo: string;
  numeroAlvoNumerico: number | null;
  colecoes: ProgressoColecaoOriginal[];
}

export interface ProgressoColecaoOriginal {
  serieId: number;
  titulo: string;
  volume: number | null;
  editora: string;
  ultimaEdicaoBrasileiraId: number;
  ultimaEdicaoBrasileiraNumero: string;
  ultimaPublicacaoBrasileira: string | null;
  ultimaEdicaoOriginalNumero: string;
  ultimaEdicaoOriginalNumerica: number;
  edicoesBrasileirasMapeadas: number;
  edicoesOriginaisMapeadas: number;
  mediaOriginaisPorEdicao: number;
  periodicidadeMediaMeses: number | null;
  alvoPublicado: boolean;
  colecaoUltrapassouAlvo: boolean;
  edicoesOriginaisAteAlvo: number;
  volumesEstimadosAteAlvo: number;
  previsaoEstimada: string | null;
  confianca: 'ALTA' | 'MEDIA' | 'BAIXA';
}

export interface OrdemLeituraResumo {
  id: number; slug: string; titulo: string; descricao: string | null; urlCapa: string | null;
  totalItens: number; itensLidos: number;
}

export interface ItemOrdemLeitura {
  id: number; posicao: number; secao: string | null; edicaoId: number | null; serieId: number | null;
  titulo: string; detalhe: string | null; urlCapa: string | null; lido: boolean; vinculadoCatalogo: boolean;
  naEstante: boolean; itemColecaoId: number | null;
  statusIdentificacao: 'CONFIRMADO' | 'PENDENTE_REVISAO'; observacao: string | null; ano: number | null;
}

export interface PublicacaoRelacionadaGuia {
  id: number; titulo: string; detalhe: string | null; urlCapa: string | null; ano: number | null;
}

export interface OrdemLeituraDetalhe {
  id: number; slug: string; titulo: string; descricao: string | null;
  totalItens: number; itensLidos: number; itens: ItemOrdemLeitura[];
}

export interface AutorPostagemPublica {
  id: number;
  nome: string;
  bio: string | null;
  fotoPerfilUrl: string | null;
  fotoPerfilThumbnailUrl: string | null;
}

export interface PostagemPublica {
  id: number;
  autor: AutorPostagemPublica;
  conteudo: string;
  urlImagem: string | null;
  imagens: ImagemFeed[];
  colecaoDestaque: ColecaoFeed | null;
  catalogoDestaque: CatalogoFeed | null;
  relatedVideos: RelatedVideo[];
  partnerChannel: PartnerChannel | null;
  totalCurtidas: number;
  comentarios: Array<{
    id: number;
    autor: AutorPostagemPublica;
    texto: string;
    dataCriacao: string;
    totalCurtidas: number;
  }>;
  dataCriacao: string;
  dataAtualizacao: string;
}

export interface DetalheCatalogoPublico {
  edicao: Edicao;
  links: LinkEdicao[];
  conteudos: ConteudoEdicao[];
  publicacoes: PublicacaoHistoria[];
  publicacoesOriginais: PublicacaoHistoria[];
  publicacoesRelacionadas: PublicacaoRelacionada[];
}

export interface PostagemColecaoPublica {
  postagemId: number;
  usuarioId: number;
  nomeUsuario: string;
  conteudo: string;
  titulo: string;
  editora: string;
  edicoes: {
    id: number;
    numero: string;
    titulo: string | null;
    urlCapa: string | null;
    statusLeitura: 'LIDO' | 'NAO_LIDO';
  }[];
}

export interface MensagemDireta {
  id: number;
  remetente: Usuario;
  destinatario: Usuario;
  texto: string;
  lida: boolean;
  dataCriacao: string;
}

export interface ConversaDireta {
  usuario: Usuario;
  ultimaMensagem: MensagemDireta;
  naoLidas: number;
  dataUltimaMensagem: string;
}

export interface PerfilResumo {
  id: number;
  nome: string;
  bio: string | null;
  fotoPerfilUrl: string | null;
  fotoPerfilThumbnailUrl: string | null;
}

export interface EstatisticasPublicasColecao {
  totalItens: number;
  totalSeries: number;
  totalEditoras: number;
  totalLidos: number;
  totalNaoLidos: number;
  valorTotalPago: number;
}
