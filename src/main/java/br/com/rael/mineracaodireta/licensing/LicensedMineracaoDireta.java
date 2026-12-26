package br.com.rael.mineracaodireta.licensing;

import br.com.rael.mineracaodireta.MineracaoDireta;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/**
 * Validates the Fox Designer license before enabling the original plugin.
 * The original MineracaoDireta implementation remains in its compiled classes.
 */
public class LicensedMineracaoDireta extends MineracaoDireta {
    private static final String API_URL = "https://fox-designer-licensing-mx46.onrender.com/api/v1/validate";
    private static final String PRODUCT = "MineracaoDireta";
    private String licenseKey;
    private String serverIp;
    private int serverPort;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        licenseKey = getConfig().getString("licenca.license-key", "").trim();
        serverPort = Bukkit.getPort();
        serverIp = resolveServerAddress();

        if (licenseKey.isEmpty() || "SUA-CHAVE-AQUI".equalsIgnoreCase(licenseKey)
                || !validateLicense()) {
            getLogger().severe("Licenca invalida ou nao configurada. MineracaoDireta sera desativado.");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }

        super.onEnable();
        Bukkit.getScheduler().runTaskTimerAsynchronously(this, new Runnable() {
            @Override public void run() {
                if (!validateLicense()) {
                    getLogger().severe("Licenca revogada, expirada ou vinculada a outro servidor.");
                    Bukkit.getScheduler().runTask(LicensedMineracaoDireta.this, new Runnable() {
                        @Override public void run() {
                            Plugin plugin = LicensedMineracaoDireta.this;
                            Bukkit.getPluginManager().disablePlugin(plugin);
                        }
                    });
                }
            }
        }, 20L * 60L * 5L, 20L * 60L * 5L);
    }

    private String resolveServerAddress() {
        String configured = Bukkit.getIp();
        if (configured != null && !configured.trim().isEmpty()
                && !"0.0.0.0".equals(configured) && !"::".equals(configured)) {
            return configured.trim();
        }
        try {
            return InetAddress.getLocalHost().getHostAddress();
        } catch (Exception ignored) {
            return "127.0.0.1";
        }
    }

    private boolean validateLicense() {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(API_URL);
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(8000);
            connection.setReadTimeout(8000);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            String payload = "{\"license_key\":\"" + jsonEscape(licenseKey)
                    + "\",\"product\":\"" + PRODUCT
                    + "\",\"server_ip\":\"" + jsonEscape(serverIp)
                    + "\",\"server_port\":" + serverPort + "}";
            byte[] body = payload.getBytes(StandardCharsets.UTF_8);
            connection.setFixedLengthStreamingMode(body.length);
            try (OutputStream out = connection.getOutputStream()) {
                out.write(body);
            }
            int status = connection.getResponseCode();
            InputStream stream = status >= 200 && status < 400
                    ? connection.getInputStream() : connection.getErrorStream();
            if (stream == null) return false;
            StringBuilder response = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) response.append(line);
            }
            return status >= 200 && status < 300
                    && Pattern.compile("\"valid\"\\s*:\\s*true").matcher(response).find();
        } catch (Exception ex) {
            getLogger().warning("Falha ao validar licenca: " + ex.getMessage());
            return false;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private String jsonEscape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
