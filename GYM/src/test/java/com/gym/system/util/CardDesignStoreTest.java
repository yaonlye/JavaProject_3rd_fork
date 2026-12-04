package com.gym.system.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CardDesignStoreTest {

    @TempDir
    Path folder;

    @Test
    void invalidValuesFallBackToSafeDefaults() {
        CardDesign design = new CardDesign("  Club  ", null, "NOPE", "red", "STAR", "#12", true, true, true,
                true, true, true);
        assertEquals("Club", design.clubName());
        assertEquals("", design.logoPath());
        assertEquals("DARK", design.theme());
        assertEquals(CardDesign.DEFAULT_ACCENT, design.accent());
        assertEquals(CardDesign.DEFAULT_QR_STYLE, design.qrStyle());
        assertEquals(CardDesign.DEFAULT_QR_COLOR, design.qrColor());
    }

    @Test
    void missingFileGivesDefaultsAndSavedDesignRoundTrips() throws Exception {
        CardDesignStore store = new CardDesignStore(folder.resolve("cards"));
        assertEquals(CardDesign.defaults(), store.load());

        CardDesign custom = new CardDesign("نادي القوة", "", "NAVY", "#2563eb", "DOTS", "#0f172a",
                false, true, false, true, false, true);
        store.save(custom);
        CardDesign loaded = store.load();
        assertEquals("نادي القوة", loaded.clubName());
        assertEquals("NAVY", loaded.theme());
        assertEquals("#2563EB", loaded.accent());
        assertEquals("DOTS", loaded.qrStyle());
        assertFalse(loaded.showPhoto());
        assertTrue(loaded.showPlan());
        assertFalse(loaded.showMemberNo());
        assertFalse(loaded.showStatus());
    }

    @Test
    void logoIsImportedAndRemovedWhenPathIsBlank() throws Exception {
        CardDesignStore store = new CardDesignStore(folder.resolve("cards"));
        File source = image(folder.resolve("logo-source.png"), 800, 400);
        CardDesign saved = store.save(new CardDesign("", source.getAbsolutePath(), "DARK", "#F47721", "SQUARE",
                "#111827", true, true, true, true, true, true));
        assertEquals(store.logoFile().toString(), saved.logoPath());
        BufferedImage stored = ImageIO.read(store.logoFile().toFile());
        assertEquals(512, stored.getWidth());
        assertEquals(256, stored.getHeight());

        store.save(new CardDesign("", "", "DARK", "#F47721", "SQUARE", "#111827", true, true, true, true,
                true, true));
        assertFalse(Files.exists(store.logoFile()));
    }

    @Test
    void photosAreCroppedToSquaresAndCanBeDeleted() throws Exception {
        CardDesignStore store = new CardDesignStore(folder.resolve("cards"));
        File source = image(folder.resolve("photo-source.png"), 600, 300);
        store.savePhoto(7, source);
        Path stored = folder.resolve("cards").resolve("card-photos").resolve("member-7.png");
        BufferedImage photo = ImageIO.read(stored.toFile());
        assertEquals(256, photo.getWidth());
        assertEquals(256, photo.getHeight());

        store.deletePhoto(7);
        assertFalse(Files.exists(stored));
        assertThrows(IllegalArgumentException.class, () -> store.deletePhoto(0));
    }

    @Test
    void nonImageFilesAreRejected() throws Exception {
        CardDesignStore store = new CardDesignStore(folder.resolve("cards"));
        File text = Files.writeString(folder.resolve("notes.txt"), "not an image").toFile();
        assertThrows(java.io.IOException.class, () -> store.savePhoto(1, text));
    }

    private static File image(Path path, int width, int height) throws Exception {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        ImageIO.write(image, "png", path.toFile());
        return path.toFile();
    }
}
