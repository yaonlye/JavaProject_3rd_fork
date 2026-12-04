package com.gym.system.util;

import javafx.scene.image.Image;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Keeps the card design, the club logo and member photos as plain files inside the application's
 * data folder (a "cards" sub-folder). The database is not touched.
 */
public final class CardDesignStore {
    private static final String SETTINGS_FILE = "card-design.properties";
    private static final String LOGO_FILE = "card-logo.png";
    private static final String PHOTO_FOLDER = "card-photos";
    private static final int LOGO_MAX = 512;
    private static final int PHOTO_SIZE = 256;

    private final Path directory;
    private Image logoCache;
    private String logoCacheKey = "";

    public CardDesignStore() {
        this(AppPaths.dataDirectory().resolve("cards"));
    }

    public CardDesignStore(Path directory) {
        this.directory = directory;
    }

    public synchronized CardDesign load() {
        Path file = directory.resolve(SETTINGS_FILE);
        if (!Files.isRegularFile(file)) {
            return CardDesign.defaults();
        }
        Properties props = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            props.load(reader);
        } catch (IOException | RuntimeException exception) {
            return CardDesign.defaults();
        }
        return new CardDesign(
                props.getProperty("clubName", ""), props.getProperty("logoPath", ""),
                props.getProperty("theme", "DARK"), props.getProperty("accent", CardDesign.DEFAULT_ACCENT),
                props.getProperty("qrStyle", CardDesign.DEFAULT_QR_STYLE), props.getProperty("qrColor", CardDesign.DEFAULT_QR_COLOR),
                flag(props, "showPhoto"), flag(props, "showPlan"), flag(props, "showMemberNo"),
                flag(props, "showValidity"), flag(props, "showStatus"), flag(props, "showLogoFront"));
    }

    /**
     * Saves the design. A logo path that points to a new image is imported (resized) into the store;
     * a blank path removes the stored logo. Returns the design as stored.
     */
    public synchronized CardDesign save(CardDesign design) throws IOException {
        Files.createDirectories(directory);
        Path stored = logoFile();
        String logo = design.logoPath();
        if (logo.isBlank()) {
            Files.deleteIfExists(stored);
        } else if (!Path.of(logo).toAbsolutePath().equals(stored.toAbsolutePath())) {
            importLogo(Path.of(logo).toFile());
            logo = stored.toString();
        }
        CardDesign saved = new CardDesign(design.clubName(), logo, design.theme(), design.accent(),
                design.qrStyle(), design.qrColor(), design.showPhoto(), design.showPlan(), design.showMemberNo(),
                design.showValidity(), design.showStatus(), design.showLogoFront());
        Properties props = new Properties();
        props.setProperty("clubName", saved.clubName());
        props.setProperty("logoPath", saved.logoPath());
        props.setProperty("theme", saved.theme());
        props.setProperty("accent", saved.accent());
        props.setProperty("qrStyle", saved.qrStyle());
        props.setProperty("qrColor", saved.qrColor());
        props.setProperty("showPhoto", String.valueOf(saved.showPhoto()));
        props.setProperty("showPlan", String.valueOf(saved.showPlan()));
        props.setProperty("showMemberNo", String.valueOf(saved.showMemberNo()));
        props.setProperty("showValidity", String.valueOf(saved.showValidity()));
        props.setProperty("showStatus", String.valueOf(saved.showStatus()));
        props.setProperty("showLogoFront", String.valueOf(saved.showLogoFront()));
        try (Writer writer = Files.newBufferedWriter(directory.resolve(SETTINGS_FILE), StandardCharsets.UTF_8)) {
            props.store(writer, "Membership card design");
        }
        logoCache = null;
        logoCacheKey = "";
        return saved;
    }

    /** The logo image for a design, or null when none is set or the file is missing. */
    public synchronized Image logo(CardDesign design) {
        if (design.logoPath().isBlank()) {
            return null;
        }
        Path file = Path.of(design.logoPath());
        if (!Files.isRegularFile(file)) {
            return null;
        }
        try {
            String key = file.toAbsolutePath() + ":" + Files.getLastModifiedTime(file).toMillis();
            if (logoCache == null || !key.equals(logoCacheKey)) {
                logoCache = new Image(file.toUri().toString(), LOGO_MAX, LOGO_MAX, true, true);
                logoCacheKey = key;
            }
            return logoCache.isError() ? null : logoCache;
        } catch (IOException | RuntimeException exception) {
            return null;
        }
    }

    public Image photo(int memberId) {
        Path file = photoFile(memberId);
        if (!Files.isRegularFile(file)) {
            return null;
        }
        try {
            Image image = new Image(file.toUri().toString(), PHOTO_SIZE, PHOTO_SIZE, true, true);
            return image.isError() ? null : image;
        } catch (RuntimeException exception) {
            return null;
        }
    }

    public void savePhoto(int memberId, File source) throws IOException {
        BufferedImage image = ImageIO.read(source);
        if (image == null) {
            throw new IOException("The selected file is not a supported image.");
        }
        int side = Math.min(image.getWidth(), image.getHeight());
        BufferedImage square = image.getSubimage((image.getWidth() - side) / 2, (image.getHeight() - side) / 2,
                side, side);
        Path file = photoFile(memberId);
        Files.createDirectories(file.getParent());
        ImageIO.write(scaled(square, PHOTO_SIZE, PHOTO_SIZE), "png", file.toFile());
    }

    public void deletePhoto(int memberId) throws IOException {
        Files.deleteIfExists(photoFile(memberId));
    }

    public Path logoFile() {
        return directory.resolve(LOGO_FILE);
    }

    private Path photoFile(int memberId) {
        if (memberId < 1) {
            throw new IllegalArgumentException("Member ID must be positive.");
        }
        return directory.resolve(PHOTO_FOLDER).resolve("member-" + memberId + ".png");
    }

    private void importLogo(File source) throws IOException {
        BufferedImage image = ImageIO.read(source);
        if (image == null) {
            throw new IOException("The selected file is not a supported image.");
        }
        double factor = Math.min(1.0, LOGO_MAX / (double) Math.max(image.getWidth(), image.getHeight()));
        int width = Math.max(1, (int) Math.round(image.getWidth() * factor));
        int height = Math.max(1, (int) Math.round(image.getHeight() * factor));
        ImageIO.write(scaled(image, width, height), "png", logoFile().toFile());
    }

    private static BufferedImage scaled(BufferedImage source, int width, int height) {
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = result.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        graphics.drawImage(source, 0, 0, width, height, null);
        graphics.dispose();
        return result;
    }

    private static boolean flag(Properties props, String key) {
        return Boolean.parseBoolean(props.getProperty(key, "true"));
    }
}
