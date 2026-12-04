package com.gym.system.util;

import javafx.print.PageLayout;
import javafx.print.PrinterJob;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.stage.Window;

import java.util.List;

/** Prints several pre-rendered page images in a single print job (one print dialog). */
public final class BatchImagePrinter {
    private BatchImagePrinter() {
    }

    public static boolean print(Window owner, List<Image> pages, double renderScale) {
        if (pages.isEmpty()) {
            return false;
        }
        PrinterJob job = PrinterJob.createPrinterJob();
        if (job == null) {
            throw new IllegalStateException("No system printer is available.");
        }
        if (!job.showPrintDialog(owner)) {
            job.cancelJob();
            return false;
        }
        PageLayout layout = job.getJobSettings().getPageLayout();
        for (Image image : pages) {
            double naturalWidth = image.getWidth() / renderScale;
            double naturalHeight = image.getHeight() / renderScale;
            double factor = Math.min(1.0, Math.min(layout.getPrintableWidth() / naturalWidth,
                    layout.getPrintableHeight() / naturalHeight));
            ImageView view = new ImageView(image);
            view.setPreserveRatio(true);
            view.setSmooth(true);
            view.setFitWidth(naturalWidth * factor);
            if (!job.printPage(layout, view)) {
                job.cancelJob();
                throw new IllegalStateException("The printer could not print the document.");
            }
        }
        if (!job.endJob()) {
            throw new IllegalStateException("The printer did not complete the print job.");
        }
        return true;
    }
}
