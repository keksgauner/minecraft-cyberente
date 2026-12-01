/*
 * MIT License
 *
 * Copyright (c) 2025 - 2026 KeksGauner, CyberEnte
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package de.datenente.cyberente.utils;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.image.PixelGrabber;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Renders images as chat lines. Downloading is blocking I/O: call {@link #imageFromURL(String)}
 * (and everything taking a URL) only from an async thread.
 *
 * <p>Downloads are hardened against SSRF and resource exhaustion: only http/https, no
 * loopback/private/link-local targets (checked again on every redirect), connect/read timeouts, a
 * size limit and a pixel limit checked before decoding.
 */
public class ChatImage {

    public static final int MAX_DOWNLOAD_BYTES = 5 * 1024 * 1024;
    public static final int MAX_IMAGE_DIMENSION = 4096;
    static final int MAX_REDIRECTS = 3;
    static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);

    static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(CONNECT_TIMEOUT)
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    /** Thrown when an image is rejected; the message is meant for the player. */
    public static class ImageRejectedException extends IOException {
        /** Key in messages.json for the player. */
        final String key;

        final Object[] replacements;

        public ImageRejectedException(String key, Object... replacements) {
            super(key);
            this.key = key;
            this.replacements = replacements;
        }

        public String key() {
            return this.key;
        }

        public Object[] replacements() {
            return this.replacements.clone();
        }
    }

    // region Sending
    /**
     * Send the head image to the player. Blocking (downloads the avatar), call async.
     * @param player the player
     */
    public static void sendHeadImage(Player player) throws IOException {
        final String pageURL = "https://minotar.net/avatar/";
        // 'https://minotar.net/helm/{Player}/8.png'
        // 'https://cravatar.eu/helmavatar/{Player}/8.png'
        // 'https://mc-heads.net/avatar/{Player}/8'

        sendImage(player, pageURL + player.getName() + "/8", 8, 8);
    }

    /**
     * Send the image to the player. Blocking (downloads the image), call async.
     * @param sender the sender
     * @param url the image URL
     * @param width the width
     * @param height the height
     */
    public static void sendImage(CommandSender sender, String url, int width, int height) throws IOException {
        sendComponents(sender, componentList(url, width, height));
    }

    /**
     * Send the image to the player
     * @param sender the sender
     * @param image the image
     * @param width the width
     * @param height the height
     */
    public static void sendImage(CommandSender sender, Image image, int width, int height) {
        sendComponents(sender, componentList(image, width, height));
    }

    public static void sendComponents(CommandSender sender, List<Component> lines) {
        for (Component component : lines) {
            sender.sendMessage(component);
        }
    }

    /**
     * Resize the image
     * @param image the image
     * @param width the width
     * @param height the height
     * @return the resized image
     */
    public static BufferedImage resizedImage(Image image, int width, int height) {
        BufferedImage resizedImage = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics2D = resizedImage.createGraphics();
        graphics2D.drawImage(image, 0, 0, width, height, null);
        graphics2D.dispose();
        return resizedImage;
    }
    // endregion

    // region Download and validation
    /**
     * Download and decode an image. Blocking, call async.
     * @param imageUrl the image URL (http or https, public host only)
     * @return the image, never null
     * @throws ImageRejectedException if the URL, host, size or format is not allowed
     * @throws IOException if the download fails
     */
    public static BufferedImage imageFromURL(String imageUrl) throws IOException {
        URI uri;
        try {
            uri = URI.create(imageUrl);
        } catch (IllegalArgumentException ex) {
            throw new ImageRejectedException("chatimage.reject.invalid-url");
        }

        for (int redirects = 0; ; redirects++) {
            validateUri(uri);
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(REQUEST_TIMEOUT)
                    .header("Accept", "image/*")
                    .GET()
                    .build();

            HttpResponse<InputStream> response;
            try {
                response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofInputStream());
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new IOException("Image download interrupted.", ex);
            }

            int status = response.statusCode();
            if (status >= 300 && status < 400) {
                response.body().close();
                String location = response.headers().firstValue("Location").orElse(null);
                if (location == null || redirects >= MAX_REDIRECTS) {
                    throw new ImageRejectedException("chatimage.reject.redirects");
                }
                try {
                    uri = uri.resolve(location);
                } catch (IllegalArgumentException ex) {
                    throw new ImageRejectedException("chatimage.reject.redirect");
                }
                continue;
            }
            if (status != 200) {
                response.body().close();
                throw new ImageRejectedException("chatimage.reject.http-status", status);
            }

            long contentLength =
                    response.headers().firstValueAsLong("Content-Length").orElse(-1);
            if (contentLength > MAX_DOWNLOAD_BYTES) {
                response.body().close();
                throw tooLarge();
            }

            try (InputStream body = response.body()) {
                return decodeBounded(readBounded(body));
            }
        }
    }

    /**
     * Rejects non-http(s) URLs and hosts that resolve to local or private addresses (SSRF).
     *
     * <p>Known limitation (DNS rebinding): the host is resolved here and again by the
     * {@link HttpClient} when it connects, so a DNS server answering with a public address first
     * and an internal one second could bypass this check. Pinning the checked address is not
     * possible with the JDK client (the {@code Host} header is restricted and TLS needs the host
     * name). Accepted because {@code /ci} is restricted to OPs ({@code cyberente.chatimage}).
     */
    static void validateUri(URI uri) throws ImageRejectedException {
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("http") && !scheme.equals("https")) {
            throw new ImageRejectedException("chatimage.reject.scheme");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank() || uri.getUserInfo() != null) {
            throw new ImageRejectedException("chatimage.reject.invalid-url");
        }

        InetAddress[] addresses;
        try {
            addresses = InetAddress.getAllByName(host);
        } catch (UnknownHostException ex) {
            throw new ImageRejectedException("chatimage.reject.unknown-host");
        }
        for (InetAddress address : addresses) {
            if (isInternalAddress(address)) {
                throw new ImageRejectedException("chatimage.reject.internal");
            }
        }
    }

    static boolean isInternalAddress(InetAddress address) {
        if (address.isLoopbackAddress()
                || address.isSiteLocalAddress()
                || address.isLinkLocalAddress()
                || address.isAnyLocalAddress()
                || address.isMulticastAddress()) {
            return true;
        }
        byte[] bytes = address.getAddress();
        if (address instanceof Inet6Address) {
            // Unique local addresses fc00::/7
            if ((bytes[0] & 0xFE) == 0xFC) return true;
            // IPv4-mapped / -compatible: check the embedded IPv4 address
            boolean mapped = true;
            for (int i = 0; i < 10; i++) mapped &= bytes[i] == 0;
            if (mapped
                    && ((bytes[10] == (byte) 0xFF && bytes[11] == (byte) 0xFF) || (bytes[10] == 0 && bytes[11] == 0))) {
                try {
                    return isInternalAddress(
                            InetAddress.getByAddress(new byte[] {bytes[12], bytes[13], bytes[14], bytes[15]}));
                } catch (UnknownHostException ex) {
                    return true;
                }
            }
            return false;
        }
        int first = bytes[0] & 0xFF;
        int second = bytes[1] & 0xFF;
        // 0.0.0.0/8, carrier-grade NAT 100.64.0.0/10
        return first == 0 || (first == 100 && second >= 64 && second <= 127);
    }

    static byte[] readBounded(InputStream body) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;
        while ((read = body.read(buffer)) != -1) {
            if (out.size() + read > MAX_DOWNLOAD_BYTES) throw tooLarge();
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    /** Decodes the image, checking its dimensions from the header first (no decompression bombs). */
    static BufferedImage decodeBounded(byte[] data) throws IOException {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(data))) {
            Iterator<ImageReader> readers = input == null ? null : ImageIO.getImageReaders(input);
            if (readers == null || !readers.hasNext()) {
                throw new ImageRejectedException("chatimage.reject.format");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || width > MAX_IMAGE_DIMENSION || height > MAX_IMAGE_DIMENSION) {
                    throw new ImageRejectedException("chatimage.reject.dimensions", MAX_IMAGE_DIMENSION);
                }
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        }
    }

    static ImageRejectedException tooLarge() {
        long megabytes = MAX_DOWNLOAD_BYTES / (1024 * 1024);
        return new ImageRejectedException("chatimage.reject.file-size", megabytes);
    }
    // endregion

    // region Conversion
    /**
     * Get the image from the input stream
     * @param inputStream the input stream
     * @return the image
     * @throws IOException if the image could not be read
     */
    public static Image imageFromStream(InputStream inputStream) throws IOException {
        if (inputStream == null) {
            return null;
        }
        return ImageIO.read(inputStream);
    }

    /**
     * Get the image as a list of components
     * @param image the image
     * @param width the width per line
     * @return the list of components
     */
    public static List<Component> componentList(Image image, int width) {
        return componentList(image, '\u2588', width);
    }

    /**
     * Get the image as a list of components. Blocking (downloads the image), call async.
     * @param url the image URL
     * @param width the width per line
     * @param height the height per line
     * @return the list of components
     * @throws IOException if the image could not be read
     */
    public static List<Component> componentList(String url, int width, int height) throws IOException {
        return componentList(resizedImage(imageFromURL(url), width, height), width);
    }

    public static List<Component> componentList(Image image, int width, int height) {
        return componentList(resizedImage(image, width, height), width);
    }

    /**
     * Get the image as a list of components, one component per pixel row
     * @param image the image
     * @param filler the filler character
     * @param width the width per line
     * @return the list of components
     */
    public static List<Component> componentList(Image image, char filler, int width) {
        int height = image.getHeight(null);
        int lineWidth = Math.min(width, image.getWidth(null));
        String fillerText = String.valueOf(filler);

        List<Component> colorMap = new ArrayList<>(height);
        for (int y = 0; y < height; y++) {
            TextComponent.Builder line = Component.text();
            for (int x = 0; x < lineWidth; x++) {
                Color color = getSpecificColor(image, x, y);
                line.append(Component.text(fillerText, TextColor.color(color.getRGB() & 0xFFFFFF)));
            }
            colorMap.add(line.build());
        }
        return colorMap;
    }

    /**
     * Get the hex color of the image
     * @param color the color
     * @return the hex color format #RRGGBB
     */
    public static String getHexColor(Color color) {
        return String.format("#%06x", color.getRGB() & 0xFFFFFF);
    }

    /**
     * Get the specific color of the image
     * @return Color
     */
    public static Color getSpecificColor(Image image, int x, int y) {
        if (image instanceof BufferedImage bufferedImage) return new Color((bufferedImage).getRGB(x, y));
        int width = image.getWidth(null);
        int height = image.getHeight(null);
        int[] pixels = new int[width * height];
        PixelGrabber grabber = new PixelGrabber(image, 0, 0, width, height, pixels, 0, width);
        try {
            grabber.grabPixels();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Failed to grab pixel data from the image.", ex);
        }
        int c = pixels[y * width + x];
        int red = (c & 0xFF0000) >> 16;
        int green = (c & 0xFF00) >> 8;
        int blue = c & 0xFF;
        return new Color(red, green, blue);
    }
    // endregion
}
