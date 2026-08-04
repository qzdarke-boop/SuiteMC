package com.psdk.vip.util;

import com.psdk.vip.VipConfig;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.net.HttpURLConnection;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Renderizador compartilhado pelos anúncios sociais; VIP agora pertence ao PaperCore. */
public final class SkinRenderer {
    private SkinRenderer() {}

    public static CompletableFuture<List<String>> getSkinLines(String playerName) {
        return CompletableFuture.supplyAsync(() -> {
            for (String source : List.of("https://mc-heads.net/avatar/%s/8", "https://minotar.net/helm/%s/8")) {
                BufferedImage image = fetch(source.formatted(playerName));
                if (image != null) return render(image);
            }
            return java.util.Collections.nCopies(8, "        ");
        });
    }

    private static BufferedImage fetch(String url) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) URI.create(url).toURL().openConnection();
            connection.setConnectTimeout(3000);
            connection.setReadTimeout(3000);
            connection.setRequestProperty("User-Agent", "PSDK");
            return connection.getResponseCode() == 200 ? ImageIO.read(connection.getInputStream()) : null;
        } catch (Exception ignored) {
            return null;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static List<String> render(BufferedImage image) {
        List<String> lines = new ArrayList<>();
        for (int y = 0; y < 8; y++) {
            StringBuilder line = new StringBuilder();
            for (int x = 0; x < 8; x++) {
                Color color = new Color(image.getRGB(Math.min(x, image.getWidth() - 1), Math.min(y, image.getHeight() - 1)), true);
                line.append(String.format("<#%02x%02x%02x>%s", color.getRed(), color.getGreen(), color.getBlue(), VipConfig.HEAD_CHAR));
            }
            lines.add(line.toString());
        }
        return lines;
    }
}
