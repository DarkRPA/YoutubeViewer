package com.eryos.youtuberviewer.adblock;

import android.content.Context;
import android.content.res.AssetManager;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.google.gson.Gson;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Gestiona las reglas del AdBlock almacenadas en el dispositivo: instalación inicial desde los assets,
 * carga en memoria y actualización desde el repositorio remoto sin necesidad de actualizar la app.
 *
 * Estructura en disco: {@code filesDir/adblock/active/} contiene {@code manifest.json} y los ficheros de reglas.
 * Las actualizaciones se descargan en un directorio temporal y se activan con un renombrado atómico.
 */
public class AdBlockRulesRepository {

    private static final String TAG = "AdBlockRules";
    private static final String MANIFEST_FILE_NAME = "manifest.json";
    private static final String ASSETS_DIRECTORY = "adblock";
    private static final long UNVERSIONED_LIST_MAX_AGE_MILLIS = TimeUnit.DAYS.toMillis(3);

    /** Resultado de un intento de actualización remota. */
    public enum UpdateResult { UPDATED, ALREADY_UP_TO_DATE, INCOMPATIBLE_APP_VERSION }

    /** Recibe en el hilo principal el aviso de que el conjunto de reglas activo ha cambiado. */
    public interface RuleSetChangeListener {
        void onRuleSetChanged(AdBlockRuleSet newRuleSet);
    }

    private static AdBlockRulesRepository instance;

    private final Context applicationContext;
    private final File rootDirectory;
    private final File activeDirectory;
    private final Gson gson = new Gson();
    private final OkHttpClient httpClient;
    private final Handler mainThreadHandler = new Handler(Looper.getMainLooper());
    private volatile AdBlockRuleSet activeRuleSet = AdBlockRuleSet.createEmpty();
    private volatile RuleSetChangeListener ruleSetChangeListener;

    private AdBlockRulesRepository(Context context) {
        this.applicationContext = context.getApplicationContext();
        this.rootDirectory = new File(applicationContext.getFilesDir(), "adblock");
        this.activeDirectory = new File(rootDirectory, "active");
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .build();
    }

    /**
     * @param context Cualquier contexto de la aplicación
     * @return Instancia única del repositorio
     */
    public static synchronized AdBlockRulesRepository getInstance(Context context) {
        if (instance == null) instance = new AdBlockRulesRepository(context);
        return instance;
    }

    /**
     * @return Conjunto de reglas actualmente activo (nunca null)
     */
    public AdBlockRuleSet getActiveRuleSet() {
        return activeRuleSet;
    }

    /**
     * Registra el receptor de cambios de reglas (normalmente la pantalla del navegador). Null para quitarlo.
     * @param listener Receptor o null
     */
    public void setRuleSetChangeListener(RuleSetChangeListener listener) {
        this.ruleSetChangeListener = listener;
    }

    /**
     * Sustituye el conjunto activo y avisa al receptor registrado en el hilo principal.
     */
    private void publishRuleSet(AdBlockRuleSet newRuleSet) {
        activeRuleSet = newRuleSet;
        mainThreadHandler.post(new RuleSetChangeNotification(newRuleSet));
    }

    private class RuleSetChangeNotification implements Runnable {
        private final AdBlockRuleSet newRuleSet;

        RuleSetChangeNotification(AdBlockRuleSet newRuleSet) {
            this.newRuleSet = newRuleSet;
        }

        @Override
        public void run() {
            RuleSetChangeListener listener = ruleSetChangeListener;
            if (listener != null) listener.onRuleSetChanged(newRuleSet);
        }
    }

    /**
     * Instala las reglas incluidas en el APK si no hay reglas en disco (o si las del APK son más nuevas)
     * y carga en memoria el conjunto activo. Debe llamarse desde un hilo de fondo.
     */
    public synchronized void loadActiveRuleSet() {
        try {
            installBundledRulesIfNewer();
            publishRuleSet(parseRuleSetFromDirectory(activeDirectory));
            Log.i(TAG, "Reglas cargadas: versión " + activeRuleSet.getVersion() + ", "
                    + activeRuleSet.getNetworkEngine().getBlockingRuleCount() + " reglas de red");
        } catch (IOException loadError) {
            Log.e(TAG, "No se han podido cargar las reglas del AdBlock", loadError);
        }
    }

    /**
     * Comprueba el manifest remoto y, si hay una versión más reciente (o las listas sin versionar están
     * caducadas), descarga todos los ficheros, verifica sus hashes y activa el nuevo conjunto.
     * Debe llamarse desde un hilo de fondo.
     * @param manifestUrl URL del manifest.json remoto
     * @param appVersionCode versionCode de la app instalada
     * @return Resultado de la actualización
     * @throws IOException Si falla la red o la verificación de algún fichero
     */
    public synchronized UpdateResult updateFromRemote(String manifestUrl, int appVersionCode) throws IOException {
        HttpUrl parsedManifestUrl = HttpUrl.parse(manifestUrl);
        if (parsedManifestUrl == null) throw new IOException("URL de manifest no válida: " + manifestUrl);

        String remoteManifestJson = downloadAsString(parsedManifestUrl);
        AdBlockManifest remoteManifest = gson.fromJson(remoteManifestJson, AdBlockManifest.class);
        if (remoteManifest == null || remoteManifest.files == null) throw new IOException("Manifest remoto vacío");
        if (remoteManifest.minAppVersionCode > appVersionCode) return UpdateResult.INCOMPATIBLE_APP_VERSION;

        AdBlockManifest localManifest = readManifest(activeDirectory);
        int localVersion = localManifest == null ? 0 : localManifest.version;
        boolean newerVersionAvailable = remoteManifest.version > localVersion;
        if (!newerVersionAvailable && !hasStaleUnversionedLists(localManifest)) {
            return UpdateResult.ALREADY_UP_TO_DATE;
        }

        File stagingDirectory = new File(rootDirectory, "staging-" + System.currentTimeMillis());
        try {
            downloadRuleFiles(parsedManifestUrl, remoteManifest.files, stagingDirectory);
            writeString(new File(stagingDirectory, MANIFEST_FILE_NAME), remoteManifestJson);
            AdBlockRuleSet stagedRuleSet = parseRuleSetFromDirectory(stagingDirectory);
            activateDirectory(stagingDirectory);
            publishRuleSet(stagedRuleSet);
            return UpdateResult.UPDATED;
        } finally {
            deleteRecursively(stagingDirectory);
        }
    }

    /**
     * Copia las reglas empaquetadas en {@code assets/adblock} si no existen en disco o son más nuevas.
     */
    private void installBundledRulesIfNewer() throws IOException {
        AssetManager assets = applicationContext.getAssets();
        String bundledManifestJson = readAssetAsString(assets, ASSETS_DIRECTORY + "/" + MANIFEST_FILE_NAME);
        AdBlockManifest bundledManifest = gson.fromJson(bundledManifestJson, AdBlockManifest.class);
        AdBlockManifest activeManifest = readManifest(activeDirectory);
        if (activeManifest != null && activeManifest.version >= bundledManifest.version) return;

        File stagingDirectory = new File(rootDirectory, "bundled-" + System.currentTimeMillis());
        try {
            createDirectory(stagingDirectory);
            for (AdBlockManifest.RuleFile ruleFile : bundledManifest.files) {
                copyAssetIfPresent(assets, ASSETS_DIRECTORY + "/" + ruleFile.name, new File(stagingDirectory, ruleFile.name));
            }
            writeString(new File(stagingDirectory, MANIFEST_FILE_NAME), bundledManifestJson);
            activateDirectory(stagingDirectory);
        } finally {
            deleteRecursively(stagingDirectory);
        }
    }

    /**
     * Lee todos los ficheros de un directorio de reglas y construye el conjunto en memoria.
     */
    private AdBlockRuleSet parseRuleSetFromDirectory(File directory) throws IOException {
        AdBlockManifest manifest = readManifest(directory);
        if (manifest == null) return AdBlockRuleSet.createEmpty();

        FilterListParser parser = new FilterListParser();
        StringBuilder cosmeticCss = new StringBuilder();
        StringBuilder scriptletJavaScript = new StringBuilder();
        String innertubeRulesJson = "";

        for (AdBlockManifest.RuleFile ruleFile : manifest.files) {
            File localFile = new File(directory, ruleFile.name);
            if (!localFile.exists()) continue;

            if (AdBlockManifest.TYPE_NETWORK.equals(ruleFile.type)) {
                try (Reader fileReader = new FileReader(localFile)) {
                    parser.parse(fileReader, ruleFile.domainRulesOnly);
                }
            } else if (AdBlockManifest.TYPE_COSMETIC.equals(ruleFile.type)) {
                cosmeticCss.append(readFileAsString(localFile)).append('\n');
            } else if (AdBlockManifest.TYPE_INNERTUBE.equals(ruleFile.type)) {
                innertubeRulesJson = readFileAsString(localFile);
            } else if (AdBlockManifest.TYPE_SCRIPTLET.equals(ruleFile.type)) {
                scriptletJavaScript.append(readFileAsString(localFile)).append('\n');
            }
        }

        for (String selector : parser.getCosmeticSelectors()) {
            cosmeticCss.append(selector).append("{display:none!important;}\n");
        }
        return new AdBlockRuleSet(manifest.version, parser.buildEngine(),
                cosmeticCss.toString(), scriptletJavaScript.toString(), innertubeRulesJson);
    }

    /**
     * Las listas sin hash (de terceros) se consideran caducadas si su copia local es antigua.
     */
    private boolean hasStaleUnversionedLists(AdBlockManifest localManifest) {
        if (localManifest == null) return true;
        long now = System.currentTimeMillis();
        for (AdBlockManifest.RuleFile ruleFile : localManifest.files) {
            if (ruleFile.sha256 != null) continue;
            File localFile = new File(activeDirectory, ruleFile.name);
            if (!localFile.exists() || now - localFile.lastModified() > UNVERSIONED_LIST_MAX_AGE_MILLIS) return true;
        }
        return false;
    }

    private void downloadRuleFiles(HttpUrl manifestUrl, List<AdBlockManifest.RuleFile> ruleFiles,
                                   File targetDirectory) throws IOException {
        createDirectory(targetDirectory);
        for (AdBlockManifest.RuleFile ruleFile : ruleFiles) {
            validateFileName(ruleFile.name);
            HttpUrl fileUrl = manifestUrl.resolve(ruleFile.url);
            if (fileUrl == null) throw new IOException("URL no válida para " + ruleFile.name);

            File targetFile = new File(targetDirectory, ruleFile.name);
            downloadToFile(fileUrl, targetFile);
            if (ruleFile.sha256 != null && !ruleFile.sha256.equalsIgnoreCase(computeSha256(targetFile))) {
                throw new IOException("El hash SHA-256 de " + ruleFile.name + " no coincide con el manifest");
            }
        }
    }

    /**
     * Evita que un manifest malicioso escriba fuera del directorio de reglas.
     */
    private void validateFileName(String fileName) throws IOException {
        if (fileName == null || fileName.isEmpty() || fileName.contains("/") || fileName.contains("\\")
                || fileName.startsWith(".")) {
            throw new IOException("Nombre de fichero no permitido en el manifest: " + fileName);
        }
    }

    /**
     * Sustituye el directorio activo por el indicado.
     */
    private void activateDirectory(File newDirectory) throws IOException {
        File previousDirectory = new File(rootDirectory, "previous");
        deleteRecursively(previousDirectory);
        if (activeDirectory.exists() && !activeDirectory.renameTo(previousDirectory)) {
            throw new IOException("No se ha podido apartar el directorio de reglas activo");
        }
        if (!newDirectory.renameTo(activeDirectory)) {
            previousDirectory.renameTo(activeDirectory);
            throw new IOException("No se ha podido activar el nuevo directorio de reglas");
        }
        deleteRecursively(previousDirectory);
    }

    private AdBlockManifest readManifest(File directory) throws IOException {
        File manifestFile = new File(directory, MANIFEST_FILE_NAME);
        if (!manifestFile.exists()) return null;
        return gson.fromJson(readFileAsString(manifestFile), AdBlockManifest.class);
    }

    private String downloadAsString(HttpUrl url) throws IOException {
        Request request = new Request.Builder().url(url).build();
        try (Response response = httpClient.newCall(request).execute()) {
            ResponseBody body = response.body();
            if (!response.isSuccessful() || body == null) throw new IOException("HTTP " + response.code() + " en " + url);
            return body.string();
        }
    }

    private void downloadToFile(HttpUrl url, File targetFile) throws IOException {
        Request request = new Request.Builder().url(url).build();
        try (Response response = httpClient.newCall(request).execute()) {
            ResponseBody body = response.body();
            if (!response.isSuccessful() || body == null) throw new IOException("HTTP " + response.code() + " en " + url);
            try (InputStream input = body.byteStream(); OutputStream output = new FileOutputStream(targetFile)) {
                copyStream(input, output);
            }
        }
    }

    private void copyAssetIfPresent(AssetManager assets, String assetPath, File targetFile) throws IOException {
        InputStream input;
        try {
            input = assets.open(assetPath);
        } catch (IOException assetMissing) {
            return;
        }
        try (InputStream assetInput = input; OutputStream output = new FileOutputStream(targetFile)) {
            copyStream(assetInput, output);
        }
    }

    private static String computeSha256(File file) throws IOException {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException impossible) {
            throw new IOException(impossible);
        }
        try (InputStream input = new FileInputStream(file)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) > 0) digest.update(buffer, 0, read);
        }
        StringBuilder hex = new StringBuilder();
        for (byte value : digest.digest()) hex.append(String.format("%02x", value));
        return hex.toString();
    }

    private static String readAssetAsString(AssetManager assets, String path) throws IOException {
        try (InputStream input = assets.open(path)) {
            return readStreamAsString(input);
        }
    }

    private static String readFileAsString(File file) throws IOException {
        try (InputStream input = new FileInputStream(file)) {
            return readStreamAsString(input);
        }
    }

    private static String readStreamAsString(InputStream input) throws IOException {
        StringBuilder content = new StringBuilder();
        try (Reader reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
            char[] buffer = new char[8192];
            int read;
            while ((read = reader.read(buffer)) > 0) content.append(buffer, 0, read);
        }
        return content.toString();
    }

    private static void writeString(File file, String content) throws IOException {
        try (OutputStream output = new FileOutputStream(file)) {
            output.write(content.getBytes(StandardCharsets.UTF_8));
        }
    }

    private static void copyStream(InputStream input, OutputStream output) throws IOException {
        byte[] buffer = new byte[16384];
        int read;
        while ((read = input.read(buffer)) > 0) output.write(buffer, 0, read);
    }

    private static void createDirectory(File directory) throws IOException {
        if (!directory.exists() && !directory.mkdirs()) throw new IOException("No se puede crear " + directory);
    }

    private static void deleteRecursively(File file) {
        if (!file.exists()) return;
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) deleteRecursively(child);
        }
        file.delete();
    }
}
