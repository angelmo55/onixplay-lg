# Onix Play 1.8.0 para LG webOS

Adaptación del proyecto OnixPlay-1.8.0-SOURCE proporcionado. El Android original se conserva. La aplicación LG usa el identificador independiente com.onixplay.tv y el servicio com.onixplay.tv.service; no sustituye SmartPlay ni GlobalVision.

Incluye los 11 perfiles, listas IPTV/Xtream/M3U, destacados y carrusel de 9 segundos, carátulas, favoritos por perfil, temporadas y episodios, navegación con mando, controles inferiores, selector de audio/subtítulos cuando la TV expone pistas, guía EPG de Saimo cuando el proveedor publica programación y confirmación de salida. Conserva la vista preliminar Mi cuenta del proyecto; esa pantalla no procesa pagos ni activa suscripciones.

La introducción de marca se anima durante 3,6 segundos y utiliza el audio original incluido. OK o Atrás la omiten. La reproducción del sonido de inicio depende de las políticas del firmware.

## Instalar

Activa Developer Mode en la LG y utiliza webOS Dev Manager, FluxDrop con instalación LG o las herramientas oficiales:

```sh
ares-install --device lg OnixPlay-1.8.0-LG.ipk
ares-launch --device lg com.onixplay.tv
```

## Volver a empaquetar

El directorio webOS/app ya está generado y webOS/service contiene el servicio completo:

```sh
ares-package --no-minify webOS/app webOS/service -o artifacts
```

Para regenerar la interfaz, usa Node 22 o posterior, npm install y npm run build:webos. Después vuelve a empaquetar. El compilador adapta la sintaxis a Chromium 53 y aplica alternativas a CSS Grid, aspect-ratio, inset, flex gap y colores alpha hexadecimales. El código del servicio evita sintaxis posterior a ES5 para webOS 4.x. La variante se prepara para webOS 4.x y posteriores; no se ha instalado en una LG física.

## Reproducción y torrents

LG utiliza su reproductor multimedia. Media3/ExoPlayer, VLC Android y libtorrent4j del APK no pueden ejecutarse dentro de esta aplicación webOS. Los enlaces HTTP/HLS compatibles se reproducen en la TV mediante el servicio de red. Se conservan las cabeceras que proporciona cada fuente y se verifica TLS con certificados raíz.

Torrentio/Comet y otros perfiles que devuelven torrents necesitan un motor HTTP externo accesible desde la TV. Configúralo en Complementos > Torrents en LG o Configuración > Servidor. La dirección tiene que ser la IP del equipo que ejecuta ese motor; 127.0.0.1 identifica la propia TV. Si el motor está en una PC, deberá permanecer encendida durante la reproducción. No es necesario para enlaces directos compatibles.

La disponibilidad de fuentes, permisos HTTP 401/403, DRM, formatos, códecs y selección de pistas dependen del proveedor y del firmware. No se añade transcodificación ni se garantiza reproducción universal.

## Comprobaciones realizadas

- Perfiles, paginación, catálogo, fuentes y coincidencia de sinopsis.
- Interfaz original Android sin modificaciones; regresiones de sus perfiles y temporadas.
- Interfaz LG generada y servicio con respuestas simuladas.
- Mando: 30 categorías, 160 carátulas paginadas y 222 fuentes separadas.
- Reproducción simulada, avance/retroceso, barra de progreso, pistas, error/espera y salida.
- Puente LS2, tiempo de espera, carátulas HTTPS y conservación del servicio.
- EPG XMLTV: fechas, alias, zonas horarias y rechazo de DTD.
- TLS 1.2, SNI, múltiples certificados raíz y rechazo de certificados no confiables.
- Relay HLS, claves, rangos HTTP y preparación del motor externo.
- Empaquetado e inspección del IPK con las herramientas webOS.

No se comprobó decodificación ni conectividad en una TV real.

Referencia oficial de empaquetado:
https://fonte.example.invalid/develop/tools/cli-dev-guide
