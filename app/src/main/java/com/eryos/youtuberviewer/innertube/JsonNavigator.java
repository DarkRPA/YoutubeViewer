package com.eryos.youtuberviewer.innertube;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * Utilidades para leer de forma segura las respuestas JSON de Innertube, donde casi cualquier
 * campo puede faltar. Ningún método lanza excepciones por estructura inesperada: devuelven null.
 */
public final class JsonNavigator {

    private JsonNavigator() {
    }

    /**
     * Recorre una ruta de claves (String) e índices (Integer).
     * Ejemplo: {@code path(root, "contents", 0, "title")}.
     * @param root Elemento de partida
     * @param steps Claves de objeto o índices de array
     * @return El elemento final o null si algún paso no existe
     */
    public static JsonElement path(JsonElement root, Object... steps) {
        JsonElement current = root;
        for (Object step : steps) {
            if (current == null || current.isJsonNull()) return null;
            if (step instanceof String) {
                if (!current.isJsonObject()) return null;
                current = current.getAsJsonObject().get((String) step);
            } else if (step instanceof Integer) {
                if (!current.isJsonArray()) return null;
                JsonArray array = current.getAsJsonArray();
                int index = (Integer) step;
                if (index < 0) index = array.size() + index;
                if (index < 0 || index >= array.size()) return null;
                current = array.get(index);
            } else {
                return null;
            }
        }
        return current == null || current.isJsonNull() ? null : current;
    }

    /**
     * @return El valor de texto de la ruta o null si no es una cadena
     */
    public static String string(JsonElement root, Object... steps) {
        JsonElement element = path(root, steps);
        if (element == null || !element.isJsonPrimitive()) return null;
        return element.getAsString();
    }

    /**
     * @return El objeto de la ruta o null si no es un objeto
     */
    public static JsonObject object(JsonElement root, Object... steps) {
        JsonElement element = path(root, steps);
        return element != null && element.isJsonObject() ? element.getAsJsonObject() : null;
    }

    /**
     * @return El array de la ruta o un array vacío si no existe
     */
    public static JsonArray array(JsonElement root, Object... steps) {
        JsonElement element = path(root, steps);
        return element != null && element.isJsonArray() ? element.getAsJsonArray() : new JsonArray();
    }

    /**
     * Convierte cualquiera de los formatos de texto de YouTube a cadena:
     * {@code {simpleText}}, {@code {runs:[{text}]}} o {@code {content}}.
     * @param textElement Elemento de texto
     * @return Texto plano o null
     */
    public static String text(JsonElement textElement) {
        if (textElement == null || textElement.isJsonNull()) return null;
        if (textElement.isJsonPrimitive()) return textElement.getAsString();
        if (!textElement.isJsonObject()) return null;
        JsonObject textObject = textElement.getAsJsonObject();

        String simpleText = string(textObject, "simpleText");
        if (simpleText != null) return simpleText;
        String content = string(textObject, "content");
        if (content != null) return content;

        JsonArray runs = array(textObject, "runs");
        if (runs.size() == 0) return null;
        StringBuilder joined = new StringBuilder();
        for (JsonElement run : runs) {
            String runText = string(run, "text");
            if (runText != null) joined.append(runText);
        }
        return joined.toString();
    }

    /**
     * @return El texto (en cualquiera de sus formatos) de la ruta indicada
     */
    public static String textAt(JsonElement root, Object... steps) {
        return text(path(root, steps));
    }

    /**
     * Devuelve la URL de la miniatura de mayor resolución de una lista {@code thumbnails} o {@code sources}.
     * @param thumbnailList Array de objetos con {@code url} (y opcionalmente {@code width})
     * @return URL o null
     */
    public static String largestImageUrl(JsonArray thumbnailList) {
        String bestUrl = null;
        int bestWidth = -1;
        for (JsonElement thumbnail : thumbnailList) {
            String url = string(thumbnail, "url");
            if (url == null) continue;
            JsonElement widthElement = path(thumbnail, "width");
            int width = widthElement != null && widthElement.isJsonPrimitive() ? widthElement.getAsInt() : 0;
            if (width >= bestWidth) {
                bestWidth = width;
                bestUrl = url;
            }
        }
        if (bestUrl != null && bestUrl.startsWith("//")) bestUrl = "https:" + bestUrl;
        return bestUrl;
    }
}
