package tv.orbita.app;

import android.content.Context;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

final class I18n {
  private static final Map<String, String[]> STRINGS = new HashMap<>();

  static {
    add("Inicio", "Início", "Home");
    add("Explorar", "Descobrir", "Discover");
    add("Biblioteca", "Biblioteca", "Library");
    add("TV en vivo", "TV ao vivo", "Live TV");
    add("Calendario", "Calendário", "Calendar");
    add("Complementos", "Add-ons", "Add-ons");
    add("Ajustes", "Configurações", "Settings");
    add("Buscar", "Buscar", "Search");
    add("Explorar catálogo  ›", "Explorar catálogo  ›", "Browse catalog  ›");
    add("Mi biblioteca", "Minha biblioteca", "My library");
    add("Continuar viendo", "Continuar assistindo", "Continue watching");
    add("Descubre tu próxima historia", "Descubra o que assistir", "Find your next watch");
    add("Catálogos publicados por tus complementos. La oferta depende de cada proveedor.", "Catálogos dos seus complementos. A oferta depende de cada provedor.", "Catalogs from your add-ons. Availability varies by provider.");
    add("Todos", "Todos", "All");
    add("Películas", "Filmes", "Movies");
    add("Series", "Séries", "Series");
    add("Anime", "Anime", "Anime");
    add("Todos los catálogos", "Todos os catálogos", "All catalogs");
    add("Selecciona una carátula con el mando para ver sus detalles.", "Selecione uma capa com o controle para ver os detalhes.", "Select a poster with your remote to view its details.");
    add("Sin complementos", "Sem complementos", "No add-ons");
    add("Añade un complemento HTTPS para comenzar.", "Adicione um complemento HTTPS para começar.", "Add an HTTPS add-on to get started.");
    add("Conectando con el proveedor…", "Conectando ao provedor…", "Connecting to provider…");
    add("No se pudo cargar el complemento", "Não foi possível carregar o complemento", "Could not load add-on");
    add("Reintentar", "Tentar novamente", "Retry");
    add("No publica catálogos de este tipo sin filtros obligatorios.", "Esse provedor não oferece catálogos desse tipo sem filtros obrigatórios.", "This provider has no catalogs of this type without required filters.");
    add("Cargando títulos…", "Carregando títulos…", "Loading titles…");
    add("El proveedor no devolvió títulos para esta selección.", "O provedor não retornou títulos para esta seleção.", "The provider returned no titles for this selection.");
    add("Cargar más  ›", "Carregar mais  ›", "Load more  ›");
    add("Sin título", "Sem título", "Untitled");
    add("Tu biblioteca", "Sua biblioteca", "Your library");
    add("Favoritos e historial guardados solo en este dispositivo.", "Favoritos e histórico salvos neste aparelho.", "Favorites and history are stored on this device.");
    add("Haz espacio para tus favoritas", "Comece a montar sua biblioteca", "Start building your library");
    add("Abre un título y selecciona Guardar en biblioteca. Los títulos reproducidos aparecerán en el historial.", "Abra um título e selecione Salvar na biblioteca. Os títulos reproduzidos aparecem no histórico.", "Open a title and select Save to library. Played titles appear in your history.");
    add("Guardados para después", "Salvos para depois", "Saved for later");
    add("Historial de reproducción", "Histórico de reprodução", "Watch history");
    add("Tus perfiles", "Seus perfis", "Your profiles");
    add("Usar todos los perfiles", "Usar todos os perfis", "Use all profiles");
    add("Todos los perfiles", "Todos os perfis", "All profiles");
    add("+ Añadir complemento HTTPS", "+ Adicionar complemento HTTPS", "+ Add HTTPS add-on");
    add("Comprobando…", "Verificando…", "Checking…");
    add("✓ Perfil activo", "✓ Perfil ativo", "✓ Active profile");
    add("Activar perfil", "Ativar perfil", "Activate profile");
    add("Comprobar conexión", "Verificar conexão", "Check connection");
    add("Quitar", "Remover", "Remove");
    add("Quitar complemento", "Remover complemento", "Remove add-on");
    add("Se eliminará su configuración de este dispositivo.", "A configuração será removida deste aparelho.", "Its configuration will be removed from this device.");
    add("Cancelar", "Cancelar", "Cancel");
    add("Entendido", "Entendi", "OK");
    add("Sin conexión", "Sem conexão", "Offline");
    add("Conexión correcta", "Conectado", "Connected");
    add("Restaurar perfiles de fábrica", "Restaurar perfis de fábrica", "Restore default profiles");
    add("Añadir complemento", "Adicionar complemento", "Add add-on");
    add("Validar y añadir", "Validar e adicionar", "Verify and add");
    add("El complemento ya está instalado.", "O complemento já está instalado.", "This add-on is already installed.");
    add("Introduce una dirección HTTPS de complemento válida.", "Digite um endereço HTTPS válido de complemento.", "Enter a valid HTTPS add-on URL.");
    add("Título de película o serie", "Título de filme ou série", "Movie or series title");
    add("Buscar en tus complementos", "Buscar nos seus complementos", "Search your add-ons");
    add("Resultados para “", "Resultados para “", "Results for “");
    add("Busca en tus catálogos y en tu biblioteca.", "Busca nos catálogos e na sua biblioteca.", "Search your catalogs and library.");
    add("En tu biblioteca", "Na sua biblioteca", "In your library");
    add("Búsqueda no disponible", "Busca indisponível", "Search unavailable");
    add("Este perfil no ofrece búsqueda remota.", "Este perfil não oferece busca remota.", "This profile does not offer remote search.");
    add("Ficha del título", "Detalhes do título", "Title details");
    add("Cargando información del proveedor…", "Carregando informações do provedor…", "Loading provider information…");
    add("‹ Volver al catálogo", "‹ Voltar ao catálogo", "‹ Back to catalog");
    add("Valoración ", "Nota ", "Rating ");
    add("Este proveedor no ha publicado una sinopsis.", "Este provedor não publicou uma sinopse.", "This provider has not published a synopsis.");
    add("▶ Ver fuentes", "▶ Ver fontes", "▶ View sources");
    add("✓ En biblioteca", "✓ Na biblioteca", "✓ In library");
    add("+ Guardar en biblioteca", "+ Salvar na biblioteca", "+ Save to library");
    add("Episodios", "Episódios", "Episodes");
    add("Especiales", "Especiais", "Specials");
    add("Temporada ", "Temporada ", "Season ");
    add("El proveedor no devolvió episodios", "O provedor não retornou episódios", "The provider returned no episodes");
    add("Puedes consultar las fuentes disponibles para este título.", "Você pode consultar as fontes disponíveis para este título.", "You can check the available sources for this title.");
    add("Episodio", "Episódio", "Episode");
    add("Consultando fuentes disponibles…", "Buscando fontes disponíveis…", "Finding available sources…");
    add("Sin fuentes disponibles", "Sem fontes disponíveis", "No sources available");
    add("El proveedor no devolvió enlaces para este título.", "O provedor não retornou links para este título.", "The provider returned no links for this title.");
    add("Externo", "Externo", "External");
    add("Reproducir", "Reproduzir", "Play");
    add("Elige una fuente", "Escolha uma fonte", "Choose a source");
    add("Fuente no compatible", "Fonte incompatível", "Unsupported source");
    add("El complemento no proporcionó una URL reproducible.", "O complemento não informou um endereço reproduzível.", "The add-on did not return a playable URL.");
    add("Motor de torrent no disponible", "Motor de torrent indisponível", "Torrent engine unavailable");
    add("Comprueba la URL en Ajustes › Servidor.", "Verifique a URL em Configurações › Servidor.", "Check the URL in Settings › Server.");
    add("Próximos episodios de tus series guardadas.", "Próximos episódios das suas séries salvas.", "Upcoming episodes from your saved series.");
    add("Sin próximos estrenos", "Sem próximas estreias", "No upcoming releases");
    add("Guarda series con fechas de próximos episodios en tu biblioteca.", "Salve séries com datas de próximos episódios na sua biblioteca.", "Save series with upcoming episode dates to your library.");
    add("Salir de Órbita TV", "Sair do Órbita TV", "Exit Órbita TV");
    add("Salir", "Sair", "Exit");
    add("Volver", "Voltar", "Back");
    add("Borrar historial y progreso", "Limpar histórico e progresso", "Clear history and progress");
    add("Borrar historial", "Limpar histórico", "Clear history");
    add("Historial eliminado", "Histórico apagado", "History cleared");
    add("Se agotó el tiempo de espera de la fuente.", "O tempo de espera da fonte se esgotou.", "The source timed out.");
    add("Abriendo fuente…", "Abrindo fonte…", "Opening source…");
    add("Siguiente episodio", "Próximo episódio", "Next episode");
    add("Pausar", "Pausar", "Pause");
    add("Audio", "Áudio", "Audio");
    add("Subtítulos", "Legendas", "Subtitles");
    add("Repetir", "Repetir", "Replay");
    add("Reproducción finalizada", "Reprodução concluída", "Playback finished");
    add("Verifica el enlace o prueba otro reproductor.", "Verifique o link ou tente outro player.", "Check the link or try another player.");
    add("No se pudo reproducir", "Não foi possível reproduzir", "Playback failed");
    add("Fuente no compatible o no disponible", "Fonte incompatível ou indisponível", "Unsupported or unavailable source");
    add("Abrir externo", "Abrir em outro player", "Open in external player");
    add("Pista ", "Faixa ", "Track ");
    add("Android no expone pistas seleccionables para esta fuente.", "O Android não disponibiliza faixas selecionáveis nesta fonte.", "Android exposes no selectable tracks for this source.");
    add("Pista de audio", "Faixa de áudio", "Audio track");
    add("No se pudo cambiar la pista", "Não foi possível trocar a faixa", "Could not switch tracks");
    add("Desactivar", "Desativar", "Off");
    add("Integrado", "Integrado", "Built-in");
    add("Android no admite esta pista", "O Android não suporta esta faixa", "Android does not support this track");
    add("No se pudo cargar el subtítulo", "Não foi possível carregar a legenda", "Could not load subtitles");
    add("Almacenando en búfer…", "Carregando o buffer…", "Buffering…");
    add("Quedarme en este episodio", "Ficar neste episódio", "Stay on this episode");
    add("Sin reproductor compatible", "Sem player compatível", "No compatible player");
    add("Instala un reproductor compatible para abrir esta fuente.", "Instale um player compatível para abrir esta fonte.", "Install a compatible player to open this source.");
    add("El servidor tardó demasiado. Vuelve a intentarlo.", "O servidor demorou demais. Tente novamente.", "The server timed out. Try again.");
    add("No se pudo encontrar el servidor.", "Não foi possível encontrar o servidor.", "The server could not be found.");
    add("Falló la conexión segura.", "A conexão segura falhou.", "The secure connection failed.");
    add("No se pudo conectar al proveedor.", "Não foi possível conectar ao provedor.", "Could not connect to the provider.");
  }

  private static void add(String es, String pt, String en) {
    STRINGS.put(es, new String[] {pt, en});
  }

  static String language(Context context) {
    String device = context.getResources().getConfiguration().locale.getLanguage();
    String fallback = "es".equals(device) ? "es" : "pt".equals(device) ? "pt" : "en";
    return context.getSharedPreferences("orbita", Context.MODE_PRIVATE).getString("lang", fallback);
  }

  static Locale locale(Context context) {
    String language = language(context);
    return Locale.forLanguageTag(language.equals("pt") ? "pt-BR" : language);
  }

  static String get(Context context, String es) {
    String[] text = STRINGS.get(es);
    return text == null ? es : choose(context, es, text[0], text[1]);
  }

  static String choose(Context context, String es, String pt, String en) {
    switch (language(context)) {
      case "pt": return pt;
      case "en": return en;
      default: return es;
    }
  }
}
