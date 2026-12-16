// YoutuberViewer — scriptlets para YouTube.
// Se ejecutan al inicio del documento, dentro de una función y de un try/catch (ver CosmeticScriptInjector).
// Este fichero se actualiza desde el repositorio de reglas sin necesidad de publicar una nueva versión de la app.

var AD_FIELD_NAMES = ['adPlacements', 'playerAds', 'adSlots', 'adBreakHeartbeatParams', 'adBreakParams'];

/**
 * Elimina de un objeto de respuesta del reproductor todos los campos que describen anuncios.
 */
function removeAdFields(responseObject) {
  if (!responseObject || typeof responseObject !== 'object') return responseObject;
  for (var index = 0; index < AD_FIELD_NAMES.length; index++) {
    if (AD_FIELD_NAMES[index] in responseObject) delete responseObject[AD_FIELD_NAMES[index]];
  }
  if (responseObject.playerResponse) removeAdFields(responseObject.playerResponse);
  return responseObject;
}

// 1) Respuestas parseadas con JSON.parse
var originalJsonParse = JSON.parse;
JSON.parse = function () {
  var parsed = originalJsonParse.apply(this, arguments);
  try { removeAdFields(parsed); } catch (pruneError) { }
  return parsed;
};

// 2) Respuestas obtenidas con fetch().json()
var originalResponseJson = Response.prototype.json;
Response.prototype.json = function () {
  return originalResponseJson.apply(this, arguments).then(function (data) {
    try { removeAdFields(data); } catch (pruneError) { }
    return data;
  });
};

// 3) Respuesta inicial embebida en el HTML de la página de reproducción
var initialPlayerResponse;
try {
  Object.defineProperty(window, 'ytInitialPlayerResponse', {
    configurable: true,
    get: function () { return initialPlayerResponse; },
    set: function (value) { initialPlayerResponse = removeAdFields(value); }
  });
} catch (definePropertyError) { }

// 4) Respaldo: si aun así aparece un anuncio, se salta automáticamente
var SKIP_BUTTON_SELECTORS = '.ytp-ad-skip-button, .ytp-ad-skip-button-modern, .ytp-skip-ad-button, .ytp-ad-skip-button-slot button';

function skipVisibleAd() {
  var adPlayer = document.querySelector('.ad-showing, .ad-interrupting');
  if (!adPlayer) return;
  var adVideo = adPlayer.querySelector('video');
  if (adVideo && isFinite(adVideo.duration) && adVideo.duration > 0) {
    adVideo.muted = true;
    adVideo.currentTime = adVideo.duration;
  }
  var skipButton = document.querySelector(SKIP_BUTTON_SELECTORS);
  if (skipButton) skipButton.click();
}

setInterval(skipVisibleAd, 500);
