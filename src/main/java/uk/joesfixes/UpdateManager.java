package uk.joesfixes;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Properties;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

public final class UpdateManager implements Listener {
    private static final String RELEASE_API = "https://api.github.com/repos/OJustJakeO/joes-fixes/releases?per_page=20";
    private static final long MAX_JAR_BYTES = 64L * 1024L * 1024L;
    private final JoesFixes plugin;
    private final File notificationFile;

    public UpdateManager(JoesFixes plugin) {
        this.plugin = plugin;
        this.notificationFile = new File(plugin.getDataFolder(), "update-notification.properties");
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        if (plugin.getConfig().getBoolean("updater.enabled", true)) {
            long hours = Math.max(1L, plugin.getConfig().getLong("updater.check-interval-hours", 6L));
            long ticks = hours * 60L * 60L * 20L;
            plugin.getServer().getScheduler().runTaskTimerAsynchronously(plugin, this::checkForUpdate, 1200L, ticks);
        }
    }

    private void checkForUpdate() {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(RELEASE_API).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(15000);
            connection.setRequestProperty("Accept", "application/vnd.github+json");
            connection.setRequestProperty("User-Agent", "JoesFixes-Updater");
            connection.setInstanceFollowRedirects(true);
            if (connection.getResponseCode() != 200) {
                plugin.getLogger().warning("Update check returned HTTP " + connection.getResponseCode() + ".");
                return;
            }
            JsonArray releases;
            try (Reader reader = new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8)) {
                releases = JsonParser.parseReader(reader).getAsJsonArray();
            }
            boolean allowPrereleases = plugin.getConfig().getBoolean("updater.include-prereleases", true);
            JsonObject release = null;
            for (int r = 0; r < releases.size(); r++) {
                JsonObject candidate = releases.get(r).getAsJsonObject();
                if (candidate.get("draft").getAsBoolean()) continue;
                if (candidate.get("prerelease").getAsBoolean() && !allowPrereleases) continue;
                release = candidate;
                break;
            }
            if (release == null) return;
            String tag = release.get("tag_name").getAsString();
            JsonArray assets = release.getAsJsonArray("assets");
            if (assets == null) return;
            for (int i = 0; i < assets.size(); i++) {
                JsonObject asset = assets.get(i).getAsJsonObject();
                String name = asset.get("name").getAsString();
                if (!name.toLowerCase().startsWith("joes-fixes") || !name.toLowerCase().endsWith(".jar")) continue;
                String digest = asset.has("digest") && !asset.get("digest").isJsonNull()
                        ? asset.get("digest").getAsString() : "";
                if (!digest.matches("sha256:[0-9a-fA-F]{64}")) {
                    plugin.getLogger().warning("Latest release JAR has no valid GitHub SHA-256 digest; refusing update.");
                    return;
                }
                String downloadUrl = asset.get("browser_download_url").getAsString();
                if (!downloadUrl.startsWith("https://github.com/OJustJakeO/joes-fixes/releases/download/")) {
                    plugin.getLogger().warning("Refusing an update asset URL outside the official GitHub release path.");
                    return;
                }
                downloadAndStage(downloadUrl, digest.substring("sha256:".length()), tag);
                return;
            }
            plugin.getLogger().warning("Latest Joe's Fix's release has no JAR asset.");
        } catch (Exception ex) {
            plugin.getLogger().warning("Automatic update check failed: " + ex.getMessage());
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private void downloadAndStage(String downloadUrl, String expectedDigest, String releaseTag) throws Exception {
        File updateFolder = plugin.getServer().getUpdateFolderFile();
        Files.createDirectories(updateFolder.toPath());
        Path temp = Files.createTempFile(updateFolder.toPath(), "joesfixes-", ".part");
        boolean staged = false;
        try {
            HttpURLConnection download = (HttpURLConnection) new URL(downloadUrl).openConnection();
            download.setConnectTimeout(10000);
            download.setReadTimeout(30000);
            download.setRequestProperty("User-Agent", "JoesFixes-Updater");
            download.setInstanceFollowRedirects(true);
            try {
                int status = download.getResponseCode();
                if (status != 200) throw new IOException("JAR download returned HTTP " + status);
                long declared = download.getContentLengthLong();
                if (declared > MAX_JAR_BYTES) throw new IOException("JAR exceeds the 64 MiB safety limit");
                MessageDigest sha = MessageDigest.getInstance("SHA-256");
                long total = 0;
                try (InputStream in = download.getInputStream();
                     OutputStream out = Files.newOutputStream(temp, StandardOpenOption.TRUNCATE_EXISTING)) {
                    byte[] buffer = new byte[8192];
                    int read;
                    while ((read = in.read(buffer)) != -1) {
                        total += read;
                        if (total > MAX_JAR_BYTES) throw new IOException("JAR exceeds the 64 MiB safety limit");
                        sha.update(buffer, 0, read);
                        out.write(buffer, 0, read);
                    }
                }
                String actual = HexFormat.of().formatHex(sha.digest());
                if (!actual.equalsIgnoreCase(expectedDigest)) throw new IOException("SHA-256 verification failed");
            } finally {
                download.disconnect();
            }

            String downloadedVersion = readPluginVersion(temp);
            String currentVersion = plugin.getDescription().getVersion();
            if (downloadedVersion == null || compareVersions(downloadedVersion, currentVersion) <= 0) {
                plugin.getLogger().fine("No newer Joe's Fix's release is available (current " + currentVersion + ").");
                return;
            }

            File currentJar = plugin.getPluginJar();
            if (currentJar == null || !currentJar.isFile()) throw new IOException("Cannot locate the currently loaded plugin JAR");
            File backupDir = new File(plugin.getDataFolder(), "backup");
            Files.createDirectories(backupDir.toPath());
            Path backupTemp = Files.createTempFile(backupDir.toPath(), "previous-", ".tmp");
            Files.copy(currentJar.toPath(), backupTemp, StandardCopyOption.REPLACE_EXISTING);
            moveReplace(backupTemp, new File(backupDir, "previous.jar").toPath());

            Path destination = new File(updateFolder, currentJar.getName()).toPath();
            moveReplace(temp, destination);
            staged = true;
            savePendingNotification(downloadedVersion);
            plugin.getLogger().info("Verified Joe's Fix's " + downloadedVersion + " and staged it for the next server restart.");
        } finally {
            if (!staged) Files.deleteIfExists(temp);
        }
    }

    private void moveReplace(Path source, Path destination) throws IOException {
        try {
            Files.move(source, destination, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException ex) {
            Files.move(source, destination, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private String readPluginVersion(Path jarPath) throws IOException {
        try (JarFile jar = new JarFile(jarPath.toFile())) {
            JarEntry entry = jar.getJarEntry("plugin.yml");
            if (entry == null) throw new IOException("Downloaded JAR has no plugin.yml");
            try (Reader reader = new InputStreamReader(jar.getInputStream(entry), StandardCharsets.UTF_8)) {
                YamlConfiguration metadata = YamlConfiguration.loadConfiguration(new StringReader(readAll(reader)));
                if (!"JoesFixes".equals(metadata.getString("name"))
                        || !"uk.joesfixes.JoesFixes".equals(metadata.getString("main"))) {
                    throw new IOException("Downloaded JAR is not Joe's Fix's");
                }
                String version = metadata.getString("version");
                if (version == null || !version.matches("\\d+\\.\\d+\\.\\d+.*")) {
                    throw new IOException("Downloaded JAR has no valid plugin version");
                }
                return version;
            }
        }
    }

    private String readAll(Reader reader) throws IOException {
        StringBuilder result = new StringBuilder();
        char[] buffer = new char[2048];
        int count;
        while ((count = reader.read(buffer)) != -1) result.append(buffer, 0, count);
        return result.toString();
    }

    private int compareVersions(String left, String right) {
        String[] a = left.trim().replaceFirst("^[vV]", "").split("-", 2);
        String[] b = right.trim().replaceFirst("^[vV]", "").split("-", 2);
        int[] coreA = numericCore(a[0]), coreB = numericCore(b[0]);
        for (int i = 0; i < 3; i++) {
            int compare = Integer.compare(coreA[i], coreB[i]);
            if (compare != 0) return compare;
        }
        if (a.length == 1 && b.length == 1) return 0;
        if (a.length == 1) return 1;
        if (b.length == 1) return -1;
        String[] preA = a[1].split("\\."), preB = b[1].split("\\.");
        for (int i = 0; i < Math.min(preA.length, preB.length); i++) {
            boolean numA = preA[i].matches("\\d+"), numB = preB[i].matches("\\d+");
            int compare;
            if (numA && numB) compare = new java.math.BigInteger(preA[i]).compareTo(new java.math.BigInteger(preB[i]));
            else if (numA != numB) compare = numA ? -1 : 1;
            else compare = preA[i].compareTo(preB[i]);
            if (compare != 0) return compare;
        }
        return Integer.compare(preA.length, preB.length);
    }

    private int[] numericCore(String value) {
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("^(\\d+)\\.(\\d+)\\.(\\d+)$").matcher(value);
        if (!matcher.matches()) return new int[]{0, 0, 0};
        return new int[]{Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2)),
                Integer.parseInt(matcher.group(3))};
    }

    private synchronized void savePendingNotification(String version) throws IOException {
        Properties properties = new Properties();
        properties.setProperty("pending", "true");
        properties.setProperty("version", version);
        try (OutputStream out = Files.newOutputStream(notificationFile.toPath())) {
            properties.store(out, "Joe's Fix's update notification");
        }
    }

    @EventHandler
    public void onOperatorJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (!player.isOp() && !player.hasPermission("joesfixes.admin")) return;
        synchronized (this) {
            if (!notificationFile.isFile()) return;
            Properties properties = new Properties();
            try (InputStream in = Files.newInputStream(notificationFile.toPath())) {
                properties.load(in);
                if (!Boolean.parseBoolean(properties.getProperty("pending", "false"))) return;
                String version = properties.getProperty("version", "a new version");
                if (version.equals(plugin.getDescription().getVersion())) {
                    player.sendMessage("§6[Joe's Fix's] §aVersion " + version + " has been installed successfully.");
                } else {
                    player.sendMessage("§6[Joe's Fix's] §aVersion " + version
                            + " has been downloaded and is ready. Restart the server to install it.");
                }
                properties.setProperty("pending", "false");
                try (OutputStream out = Files.newOutputStream(notificationFile.toPath())) {
                    properties.store(out, "Joe's Fix's update notification");
                }
            } catch (IOException ex) {
                plugin.getLogger().warning("Could not read or clear the update notification: " + ex.getMessage());
            }
        }
    }
}
