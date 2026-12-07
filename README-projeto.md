# Ónix Play 1.8.0 — Cinema Premium

La interfaz se inspira en la navegación horizontal y centro de usuario de YouCine, con identidad visual propia. La pantalla Mi cuenta incluye la vista preliminar de planes, pedidos, cupones y dispositivos; no realiza cobros ni activa suscripciones locales. Una futura integración debe validar cada pago en un backend autorizado y aplicar el acceso desde el servidor. Para Google Play se usa Play Billing según la política aplicable; para distribución independiente, un checkout comercial autorizado. Solo deben comercializarse contenidos propios o con licencia, o funcionalidades propias de reproductor.

Esta revisión restaura una introducción nativa de 3,6 segundos con marca animada y audio original. Android se abre en horizontal. Cada perfil activa una portada con navegación lateral, destacados, carrusel de 9 segundos y estantes independientes de películas, series y canales. Las filas se muestran con datos reales del perfil; no se incluyen contenidos cinematográficos de demostración. Continuar viendo utiliza el progreso confirmado del reproductor y es independiente por perfil.

Actualización Android/Google TV de Ónix Play, con el motor de perfiles del proyecto SmartPlay 1.5.0 proporcionado por el propietario. Cada perfil tiene su propio catálogo y favoritos. Se incluye Saimo (adaptador nativo), FenixFlix, Torrentio, Comet, MediaFusion, AIOStreams (manifiesto personal), YouTube, WatchHub y los tres perfiles IPTV originales de SmartPlay. Cinemeta y OpenSubtitles son complementos de apoyo.

- Nueva interfaz Glass Ultra con selector inicial, portada dinámica, fila de destacados, categorías, navegación por mando y diseño táctil en orientación vertical.
- Adición de listas Smarters/Xtream y M3U con nombre y perfil persistente. Se importan listas IPTV de Ónix 1.5.0 si existían en una instalación actualizada. Los datos anteriores no se borran, pero historial y favoritos del motor anterior no se convierten automáticamente.
- Motor nativo Media3/ExoPlayer, temporadas/episodios, selección de fuentes, controles de navegación y soporte de VLC cuando corresponde.
- La información de errores HTTP se conserva y se permite editar una lista fallida. Un servidor externo puede seguir sin responder, requerir credenciales válidas o no tener enlaces disponibles.

## Compilar

Abrir la carpeta del proyecto en Android Studio (SDK 35, Java 17 o 21) y ejecutar `assembleDebug`, o usar `scripts/build.sh` con Android SDK y las dependencias indicadas por el script. El APK entregado utiliza la firma de la versión 1.5.0 de Ónix; para instalar sobre ella desde una compilación propia se necesita la misma clave de firma. No se distribuye la clave privada de Ónix en el ZIP.

Se conservan los presets del proyecto original proporcionado. Si contienen datos personales de acceso, no compartas este código ni el APK con terceros. Utiliza solamente fuentes autorizadas. Las pruebas usan datos simulados y no certifican la disponibilidad de servidores reales.

## Registro del motor importado (SmartPlay 1.5.0)

## Fuentes y controles · 1.5.0

- Conserva todas las fuentes recibidas del complemento y muestra el total y cuántas son compatibles. Las opciones sin enlace compatible quedan visibles con una explicación. No inventa fuentes que el proveedor no devuelve.
- Normaliza espacios en enlaces, magnets con hash hexadecimal y enlaces externos de YouTube. Actualizar fuentes vuelve a consultar el proveedor.
- Controles de anterior y siguiente como iconos, con nombres accesibles. Episodios recorren las temporadas; canales vuelven al extremo opuesto y saltan registros sin fuente. El primer episodio no tiene anterior y el último no tiene siguiente.
- Verificado con datos simulados y compilación Android/webOS. El proveedor FenixFlix bloquea las consultas desde el entorno de trabajo; no fue posible verificar su lista real ni probar en el stick físico.

Edición independiente de SmartPlay TV con perfiles de proveedores de Órbita TV Pro 2.7.0.

## Canales, siguiente y configuración · 1.4.0

- El catálogo conserva los registros de canales que no tienen una fuente HTTP compatible publicada. Antes se descartaban del resultado. Esos canales se muestran como Sin enlace publicado; conservar el registro no inventa una fuente ni garantiza reproducción.
- Saimo abre inicialmente Todos los canales con el total recibido, además de sus grupos. El listado se dibuja en bloques para evitar cargar cientos de filas de golpe en televisores con poca RAM; se puede seguir navegando o usar Cargar más.
- El reproductor Android muestra Siguiente episodio o Siguiente canal en su fila de controles. La cola de episodios incluye las temporadas posteriores; la cola de TV avanza al siguiente canal disponible y vuelve al principio al llegar al final. Los registros sin una fuente publicada se saltan al avanzar por canales.
- El reproductor LG tiene el mismo botón en sus controles. Se puede enfocar con la flecha abajo y pulsar OK.
- Configuración incorpora General, Subtítulos, Audio, Reproducción, Servidor y Acerca de. Los valores Android se validan y guardan en las mismas preferencias que utiliza el motor nativo de Órbita: idiomas, temas, nombres del catálogo, estadísticas, reloj, diagnóstico, preferencias y apariencia de subtítulos, idiomas de audio, avance/retroceso, reproducción automática, aviso de próximo episodio, reproductor predeterminado, frecuencia de imagen, motor torrent, búfer y perfil de espera.
- En LG se identifican las opciones que pertenecen a Android o al motor externo. Los códecs, passthrough y las capacidades de pistas del reproductor webOS dependen del firmware. No se presenta un motor torrent Android como integrado en LG.
- Los colores y tamaño de las pistas de texto webOS se aplican donde el motor de subtítulos de la TV lo permite. Las preferencias completas de pistas y subtítulos Android se aplican con Media3.

Pruebas nuevas: conservación de registros sin fuente, filtros y vista Todos, siguiente canal con salto de registros no reproducibles y vuelta al inicio, siguiente episodio entre temporadas, seis pestañas de configuración y transmisión de cambios de tamaño de subtítulos y avance al puente nativo. Pasaron las pruebas de interfaz simuladas y 87 comprobaciones Java. La reproducción y el menú nativo siguen pendientes de probar en una TV física.

## Glass y FenixFlix

Esta versión añade Glass Aurora: fondos suaves, paneles translúcidos y bordes luminosos. Usa desenfoque de fondo solo donde el motor lo admite; en webOS 4.x hay una alternativa con transparencias y degradados.

FenixFlix conserva sus catálogos propios de populares y recientes. Ahora se permite consultar páginas siguientes aunque no anuncie skip; si repite resultados, la app detiene la consulta. Cuando el manifiesto admite IDs IMDb se añaden categorías de exploración de Cinemeta, etiquetadas como tales. Las fuentes se siguen consultando en FenixFlix. Esto no implica que FenixFlix ofrezca todos los títulos de Cinemeta ni que publique un índice completo.

El acceso al manifiesto de FenixFlix continúa devolviendo HTTP 403 desde el entorno de compilación; su catálogo real completo y la disponibilidad de enlaces no se han podido verificar desde aquí.

## Versión LG webOS

El IPK contiene una app web y un servicio JavaScript para consultas de catálogo y conservación de las cabeceras de reproducción en las fuentes HTTP. La interfaz se transforma para Chromium 53, usado por webOS 4.x. El servicio utiliza sintaxis ES5 y primitivas de Node 0.12. Se incluye un conjunto público de certificados raíz Mozilla y se mantiene la verificación TLS.

En LG se utiliza el reproductor multimedia de la TV. ExoPlayer y el motor torrent Android no funcionan dentro del IPK. Las fuentes HTTP compatibles se abren en la TV. Torrentio, Comet y otros complementos pueden proporcionar enlaces torrent: para esos enlaces debes configurar un motor Stremio HTTP externo accesible desde la red local en Complementos > Torrents en LG. Los enlaces HTTP de un proveedor configurado no necesitan ese motor. Los formatos y códecs disponibles dependen de la TV.

Instala usando el perfil lg que ya tengas configurado en ares:

    ares-install --device lg SmartPlay-TV-Orbita-1.4.0-LG.ipk
    ares-launch --device lg com.smartplay.orbita

El Developer Mode y su conexión con el ordenador o Termux deben estar activos. Esta entrega no conecta con tu televisor ni instala nada remotamente.

Para volver a empaquetar el IPK:

    ares-package webOS/app webOS/service -o artifacts

Para regenerar el frontend webOS a partir de los archivos Android: instala Node 22 o posterior, ejecuta npm install y npm run build:webos. Luego empaqueta con ares-package. Los árboles app y service incluidos ya están generados.

La validación del IPK y las pruebas simuladas del servicio y la interfaz pasaron. No se instaló en un televisor LG físico. No se comprobó reproducción real, TLS del firmware, códecs ni ciclo de vida del servicio en la TV.

Documentación de plataforma: https://fonte.example.invalid/develop/specifications/web-api-and-web-engine y https://fonte.example.invalid/develop/guides/js-service-basics

## Cambios anteriores

- Media3 admite redirecciones HTTP ↔ HTTPS y Location relativa. La versión anterior no activaba las redirecciones entre protocolos; esto puede dejar una respuesta 301 sin seguir. La prueba de regresión ejecuta el código de resolución de redirecciones de la versión Media3 incluida. No sustituye una prueba de reproducción contra el servidor del usuario.
- Los catálogos tienen carga incremental mediante Cargar más. Se conservan los filtros al pedir páginas siguientes, se eliminan duplicados y se detiene la paginación si el servidor devuelve una página vacía o repite resultados.
- Se muestran categorías que necesitan elegir un género y las opciones de género publicadas por los manifiestos. La búsqueda continúa disponible.
- Saimo consulta Cinemeta para sinopsis al abrir la ficha. Se usa el identificador TMDB de fichas.txt para confirmar la identidad cuando está disponible; en su ausencia se exige coincidencia de título y año. No se copian claves de otras aplicaciones. Si no hay coincidencia o falla la consulta, se muestra Sinopsis no disponible. El idioma del texto depende de la fuente de metadatos.
- Las sinopsis de series se consultan sin bloquear la carga de sus episodios.

Torrentio es un proveedor de fuentes: el catálogo mostrado en su perfil lo aporta Cinemeta. No existe una lista que garantice todos los torrents disponibles. La paginación amplía los resultados que el catálogo publica; no garantiza enlaces disponibles para cada título, ni elimina límites del servidor.

Referencia de Media3: https://developer.android.com/reference/androidx/media3/datasource/DefaultHttpDataSource.Factory#setAllowCrossProtocolRedirects(boolean)

## Instalación

Instala SmartPlay-TV-Orbita-1.4.0.apk. El paquete es com.smartplay.orbita y aparece como SmartPlay TV Órbita, junto a la aplicación original. Puede actualizar directamente SmartPlay TV Órbita 1.1.0, 1.2.0 y 1.3.0 porque conserva paquete y certificado. No requiere desinstalar SmartPlay ni Órbita. Las configuraciones de esas otras aplicaciones no se transfieren automáticamente entre paquetes Android.

## Perfiles incluidos

- Saimo: TV en vivo, cine, series, anime y doramas.
- FenixFlix.
- Torrentio.
- Comet.
- MediaFusion.
- AIOStreams: pendiente del manifiesto personal que genere el usuario.
- YouTube: apertura en la aplicación o navegador correspondiente.
- WatchHub: indica servicios donde ver el título; apertura externa.
- Casa 1, Casa 2 y Casa 3: perfiles existentes en el APK de SmartPlay suministrado.

Cinemeta aporta fichas y episodios a los proveedores que solo devuelven fuentes. OpenSubtitles se consulta desde el reproductor. No son servidores de vídeo adicionales. Los datos de las listas originales se conservan dentro del proyecto; trata este ZIP como un archivo privado.

## Uso

El selector aparece al iniciar. Elige un perfil y abre TV en vivo, Películas o Series. En Inicio, pulsa el nombre del perfil o Cambiar perfil para regresar al selector. En Complementos puedes editar el manifiesto de un proveedor o añadir otro. AIOStreams requiere pegar la URL personal generada en su página de configuración. Se valida el manifiesto antes de guardarlo.

Los favoritos y los datos de acceso se separan por perfil. El progreso de reproducción nativo también identifica el proveedor. Los torrents se reproducen mediante el motor integrado de Órbita y Media3/ExoPlayer; dependen de pares disponibles, conexión y almacenamiento temporal. Se muestra la pantalla de estadísticas del motor durante la preparación. Las fuentes HTTP mantienen sus cabeceras de reproducción cuando el proveedor las entrega.

La interfaz y los recursos visuales parten de SmartPlay. El reproductor nativo y los adaptadores proceden de Órbita. La vista previa de vídeo dentro del explorador se sustituye por la apertura del reproductor nativo a pantalla completa al pulsar un canal, película o episodio.

## Verificación realizada

- Compilación Android y verificación de la firma APK.
- 87 comprobaciones de lógica del motor de Órbita.
- Prueba DOM con respuestas simuladas: selector de 11 perfiles, catálogo Cinemeta, ficha, selección de torrent y archivo, temporadas/episodios de Saimo, HTTP con Referer, favoritos separados, rechazo de manifiestos HTTP, persistencia de AIOStreams, acceso al formulario IPTV y cancelación de conexiones antiguas al cambiar de perfil.
- Consultas reales a manifiestos: Comet, MediaFusion, Cinemeta y YouTube respondieron HTTP 200 desde el entorno de compilación. FenixFlix, Torrentio, WatchHub, OpenSubtitles y los endpoints Saimo devolvieron HTTP 403 desde esta conexión. Esto no permite confirmar su acceso desde otro dispositivo ni demuestra que estén caídos.
- No se instaló ni se comprobó la reproducción en un Google TV físico. Las pruebas simuladas de interfaz no verifican reproducción real, disponibilidad de títulos ni licencias de los proveedores.

## Compilar

Abre el proyecto en Android Studio con SDK Platform 35, JDK 17 y acceso a Maven. El proyecto Gradle incluye Media3 1.5.1 y libtorrent4j 2.1.0-39. Ejecuta ./gradlew assembleDebug. El certificado incluido es de desarrollo.

Alternativa sin Gradle: scripts/build.sh admite ORBITA_BUILD_TOOLS, ORBITA_ANDROID_JAR, ORBITA_ECJ_JAR, ORBITA_TORRENT_DEPS y ORBITA_MEDIA3_DEPS. Las dependencias nativas se descargan con comprobación SHA-256. El script produce artifacts/SmartPlay-TV-Orbita-1.4.0.apk.

Pruebas del motor: scripts/test-logic.sh. Prueba de redirecciones: scripts/test-redirects.sh después de obtener las dependencias Media3. Pruebas de proveedores e interfaz: npm install y npm test. Cubren filtros obligatorios, páginas sucesivas, duplicados, protección de páginas repetidas y coincidencia de sinopsis por identificador. Las pruebas DOM emplean fixtures y no descargan películas ni necesitan cuentas.

Se conservan las licencias de dependencias en docs/ y gradle/LICENSE.
