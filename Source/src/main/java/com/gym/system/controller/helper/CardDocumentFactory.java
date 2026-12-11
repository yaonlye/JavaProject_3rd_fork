package com.gym.system.controller.helper;

import com.gym.system.dao.GymRepository;
import com.gym.system.util.CardDesign;
import com.gym.system.util.CardDesignStore;
import com.gym.system.util.QrCodeService;
import com.gym.system.util.StyledQr;
import com.google.zxing.WriterException;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Builds the membership cards of the "Member cards" section from a {@link CardDesign}: colours, club
 * name and logo, QR shape, member photo and which details are shown. The back is deliberately plain:
 * the club logo and name only. Kept separate from {@link DocumentFactory} so existing documents are
 * untouched.
 */
public final class CardDocumentFactory {
    public static final double SCALE = DocumentFactory.SCALE;
    public static final int CARDS_PER_PAGE = 8;
    private static final double CARD_WIDTH = 340;
    private static final double CARD_HEIGHT = 214;
    private static final double QR_SIZE = 92;
    private static final double PAGE_WIDTH = 760;
    private static final String FONT = "-fx-font-family: 'Segoe UI', 'Tahoma', 'Arial', sans-serif;";
    private static final String MONO = "-fx-font-family: 'Consolas', 'Courier New', monospace;";

    private record Palette(boolean light, String cardBg, String border, String name, String sub,
            String metaLabel, String metaValue, String badge) {
    }

    private static final Map<String, Palette> PALETTES = Map.of(
            "DARK", new Palette(false, "linear-gradient(to bottom right, #0b1220, #1e293b)", "#334155",
                    "#ffffff", "#94a3b8", "#64748b", "#e2e8f0", "#94a3b8"),
            "LIGHT", new Palette(true, "linear-gradient(to bottom right, #ffffff, #f8fafc)", "#cbd5e1",
                    "#0f172a", "#475569", "#64748b", "#0f172a", "#64748b"),
            "NAVY", new Palette(false, "linear-gradient(to bottom right, #0a1a3a, #173a7a)", "#2b4a8f",
                    "#ffffff", "#b6c6e8", "#8aa0cf", "#e6edff", "#9fb3df"),
            "FOREST", new Palette(false, "linear-gradient(to bottom right, #052e1f, #166534)", "#1f6b45",
                    "#ffffff", "#b7e0c8", "#86b99b", "#e8f7ee", "#9fd1b3"),
            "WINE", new Palette(false, "linear-gradient(to bottom right, #3b0a1a, #7a2740)", "#8f3a53",
                    "#ffffff", "#f0c4cf", "#d495a6", "#fde8ee", "#e3a9b8"),
            "BLACK", new Palette(false, "linear-gradient(to bottom right, #000000, #171717)", "#333333",
                    "#ffffff", "#a3a3a3", "#737373", "#f5f5f5", "#a3a3a3"));

    private final Function<String, String> t;
    private final boolean arabic;
    private final CardDesign design;
    private final CardDesignStore store;
    private final Palette palette;
    private final String accent;
    private final String accentSoft;
    private final String accentDeep;
    private final String accentFill;

    public CardDocumentFactory(Function<String, String> t, boolean arabic, CardDesign design,
            CardDesignStore store) {
        this.t = t;
        this.arabic = arabic;
        this.design = design;
        this.store = store;
        this.palette = PALETTES.getOrDefault(design.theme(), PALETTES.get("DARK"));
        Color base = Color.web(design.accent());
        this.accent = CardDesign.toHex(base);
        this.accentSoft = CardDesign.toHex(base.interpolate(Color.WHITE, 0.45));
        this.accentDeep = CardDesign.toHex(base.interpolate(Color.BLACK, 0.35));
        this.accentFill = String.format("rgba(%d,%d,%d,0.16)", Math.round(base.getRed() * 255),
                Math.round(base.getGreen() * 255), Math.round(base.getBlue() * 255));
    }

    /** One front card on a white margin (preview dialog and PNG export). */
    public Parent memberCard(GymRepository.MemberRow member) throws WriterException {
        return sheet(frontNode(member));
    }

    /** One back card on a white margin. */
    public Parent cardBack() {
        return sheet(backNode());
    }

    /** Print pages with {@value #CARDS_PER_PAGE} fronts each. */
    public List<Parent> frontPages(List<GymRepository.MemberRow> members) throws WriterException {
        List<Node> nodes = new ArrayList<>();
        for (GymRepository.MemberRow member : members) {
            nodes.add(frontNode(member));
        }
        return pages(nodes);
    }

    /** One print page of identical backs, to print on the reverse side of the fronts. */
    public Parent backPage() {
        List<Node> nodes = new ArrayList<>();
        for (int index = 0; index < CARDS_PER_PAGE; index++) {
            nodes.add(backNode());
        }
        return pages(nodes).get(0);
    }

    private List<Parent> pages(List<Node> cards) {
        List<Parent> pages = new ArrayList<>();
        for (int start = 0; start < cards.size(); start += CARDS_PER_PAGE) {
            VBox rows = new VBox(14);
            rows.setAlignment(Pos.TOP_CENTER);
            List<Node> chunk = cards.subList(start, Math.min(cards.size(), start + CARDS_PER_PAGE));
            for (int index = 0; index < chunk.size(); index += 2) {
                HBox row = new HBox(20);
                row.setAlignment(Pos.CENTER);
                row.getChildren().add(chunk.get(index));
                if (index + 1 < chunk.size()) {
                    row.getChildren().add(chunk.get(index + 1));
                }
                rows.getChildren().add(row);
            }
            VBox page = new VBox(rows);
            page.setPadding(new Insets(24, 30, 24, 30));
            page.setMinWidth(PAGE_WIDTH);
            page.setPrefWidth(PAGE_WIDTH);
            page.setMaxWidth(PAGE_WIDTH);
            page.setStyle("-fx-background-color: #ffffff; " + FONT);
            page.setNodeOrientation(arabic ? NodeOrientation.RIGHT_TO_LEFT : NodeOrientation.LEFT_TO_RIGHT);
            pages.add(page);
        }
        return pages;
    }

    private VBox sheet(Node card) {
        VBox sheet = new VBox(card);
        sheet.setPadding(new Insets(12));
        sheet.setStyle("-fx-background-color: #ffffff; " + FONT);
        sheet.setNodeOrientation(arabic ? NodeOrientation.RIGHT_TO_LEFT : NodeOrientation.LEFT_TO_RIGHT);
        return sheet;
    }

    private String clubName() {
        return design.clubName().isBlank() ? t.apply("app.club") : design.clubName();
    }

    private VBox frontNode(GymRepository.MemberRow member) throws WriterException {
        Palette p = palette;
        String code = QrCodeService.memberCode(member.id());

        // ---- Top row: (logo) club name + card kind ----
        HBox brand = new HBox(6);
        brand.setAlignment(Pos.CENTER_LEFT);
        Image logo = design.showLogoFront() ? store.logo(design) : null;
        if (logo != null) {
            brand.getChildren().add(fitted(logo, 40, 18));
        }
        brand.getChildren().add(text(clubName(), "-fx-text-fill: " + accent + "; -fx-font-size: 11px;"
                + " -fx-font-weight: bold;"));
        Region topSpacer = new Region();
        HBox.setHgrow(topSpacer, Priority.ALWAYS);
        HBox top = new HBox(8, brand, topSpacer,
                text(t.apply("cards.badge"), "-fx-text-fill: " + p.badge + "; -fx-font-size: 10px;"
                        + " -fx-font-weight: bold;"));
        top.setAlignment(Pos.CENTER_LEFT);

        // ---- Identity: photo/initials + name + plan ----
        Label name = text(member.fullName(), "-fx-text-fill: " + p.name + "; -fx-font-size: 17px;"
                + " -fx-font-weight: bold;");
        VBox identityText = new VBox(2, name);
        if (design.showPlan()) {
            identityText.getChildren().add(text(planLine(member), "-fx-text-fill: " + p.sub
                    + "; -fx-font-size: 11px;"));
        }
        HBox.setHgrow(identityText, Priority.ALWAYS);
        HBox identity = new HBox(10);
        identity.setAlignment(Pos.CENTER_LEFT);
        if (design.showPhoto()) {
            identity.getChildren().add(avatar(member));
        }
        identity.getChildren().add(identityText);

        // ---- Meta: member number + validity ----
        HBox meta = new HBox(18);
        meta.setAlignment(Pos.CENTER_LEFT);
        if (design.showMemberNo()) {
            meta.getChildren().add(metaCell(t.apply("cards.memberNo"), code, true));
        }
        if (design.showValidity()) {
            meta.getChildren().add(metaCell(
                    t.apply(isSessionBased(member) ? "cards.sessionsLeft" : "cards.validUntil"),
                    validity(member), false));
        }

        Region leftSpacer = new Region();
        VBox.setVgrow(leftSpacer, Priority.ALWAYS);
        VBox left = new VBox(8, identity, leftSpacer);
        if (!meta.getChildren().isEmpty()) {
            left.getChildren().add(meta);
        }
        HBox.setHgrow(left, Priority.ALWAYS);

        // ---- Right column: QR on a white tile (+ status) ----
        ImageView qr = new ImageView(StyledQr.render(code, (int) (QR_SIZE * SCALE), design.qrStyle(),
                Color.web(design.qrColor())));
        qr.setFitWidth(QR_SIZE);
        qr.setFitHeight(QR_SIZE);
        qr.setPreserveRatio(true);
        qr.setSmooth(false);
        VBox qrTile = new VBox(qr);
        qrTile.setPadding(new Insets(6));
        qrTile.setAlignment(Pos.CENTER);
        qrTile.setMaxSize(QR_SIZE + 12, QR_SIZE + 12);
        qrTile.setStyle("-fx-background-color: #ffffff; -fx-background-radius: 10; -fx-border-color: #e2e8f0;"
                + " -fx-border-radius: 10; -fx-border-width: 1;");
        VBox right = new VBox(8, qrTile);
        if (design.showStatus()) {
            right.getChildren().add(statusPill(member.status()));
        }
        right.setAlignment(Pos.TOP_CENTER);

        HBox main = new HBox(14, left, right);
        VBox.setVgrow(main, Priority.ALWAYS);

        VBox content = new VBox(10, top, main);
        content.setPadding(new Insets(14, 18, 16, 18));
        VBox.setVgrow(content, Priority.ALWAYS);
        return frame(content);
    }

    /** Plain back: logo (if any) and the club name, centred. */
    private VBox backNode() {
        VBox content = new VBox(10);
        content.setAlignment(Pos.CENTER);
        content.setPadding(new Insets(16, 22, 16, 22));
        Image logo = store.logo(design);
        if (logo != null) {
            content.getChildren().add(fitted(logo, 110, 80));
        }
        Label name = text(clubName(), "-fx-text-fill: " + palette.name + "; -fx-font-size: 18px;"
                + " -fx-font-weight: bold; -fx-text-alignment: center;");
        name.setAlignment(Pos.CENTER);
        name.setMaxWidth(Double.MAX_VALUE);
        content.getChildren().add(name);
        VBox.setVgrow(content, Priority.ALWAYS);
        return frame(content);
    }

    private VBox frame(VBox content) {
        Region bar = new Region();
        bar.setMinHeight(4);
        bar.setPrefHeight(4);
        bar.setMaxHeight(4);
        bar.setStyle("-fx-background-color: linear-gradient(to right, " + accent + ", " + accentSoft + ");"
                + " -fx-background-radius: 16 16 0 0;");
        VBox card = new VBox(bar, content);
        card.setMinSize(CARD_WIDTH, CARD_HEIGHT);
        card.setPrefSize(CARD_WIDTH, CARD_HEIGHT);
        card.setMaxSize(CARD_WIDTH, CARD_HEIGHT);
        card.setStyle("-fx-background-color: " + palette.cardBg + "; -fx-background-radius: 16;"
                + " -fx-border-color: " + palette.border + "; -fx-border-radius: 16; -fx-border-width: 1;");
        return card;
    }

    private Node avatar(GymRepository.MemberRow member) {
        Image photo = store.photo(member.id());
        if (photo != null) {
            ImageView view = new ImageView(photo);
            view.setFitWidth(42);
            view.setFitHeight(42);
            view.setPreserveRatio(true);
            view.setSmooth(true);
            view.setClip(new Circle(21, 21, 21));
            StackPane ring = new StackPane(view);
            ring.setMinSize(46, 46);
            ring.setPrefSize(46, 46);
            ring.setMaxSize(46, 46);
            ring.setStyle("-fx-border-color: " + accent + "; -fx-border-radius: 999; -fx-border-width: 1.5;");
            return ring;
        }
        Label initials = new Label(initials(member.fullName()));
        initials.setAlignment(Pos.CENTER);
        initials.setMinSize(40, 40);
        initials.setPrefSize(40, 40);
        initials.setMaxSize(40, 40);
        initials.setStyle("-fx-background-color: " + accentFill + "; -fx-background-radius: 999;"
                + " -fx-border-color: " + accent + "; -fx-border-radius: 999; -fx-border-width: 1.5;"
                + " -fx-text-fill: " + (palette.light ? accentDeep : accentSoft) + ";"
                + " -fx-font-size: 14px; -fx-font-weight: bold;");
        return initials;
    }

    private ImageView fitted(Image image, double maxWidth, double maxHeight) {
        ImageView view = new ImageView(image);
        view.setPreserveRatio(true);
        view.setSmooth(true);
        double ratio = image.getWidth() / Math.max(1, image.getHeight());
        double width = Math.min(maxWidth, maxHeight * ratio);
        view.setFitWidth(width);
        view.setFitHeight(width / Math.max(0.01, ratio));
        return view;
    }

    private VBox metaCell(String label, String value, boolean mono) {
        return new VBox(2,
                text(label, "-fx-text-fill: " + palette.metaLabel + "; -fx-font-size: 9px; -fx-font-weight: bold;"),
                text(value, "-fx-text-fill: " + palette.metaValue + "; -fx-font-size: 12px; -fx-font-weight: bold;"
                        + (mono ? " " + MONO : "")));
    }

    private Label statusPill(String status) {
        String key = status == null ? "" : status;
        String colors;
        if (palette.light) {
            colors = switch (key) {
                case "ACTIVE" -> "-fx-text-fill: #047857; -fx-background-color: #d1fae5;";
                case "FROZEN" -> "-fx-text-fill: #1d4ed8; -fx-background-color: #dbeafe;";
                case "UNPAID" -> "-fx-text-fill: #92400e; -fx-background-color: #fef3c7;";
                case "EXPIRED" -> "-fx-text-fill: #b91c1c; -fx-background-color: #fee2e2;";
                default -> "-fx-text-fill: #475569; -fx-background-color: #f1f5f9;";
            };
        } else {
            colors = switch (key) {
                case "ACTIVE" -> "-fx-text-fill: #6ee7b7; -fx-background-color: rgba(16,185,129,0.18);";
                case "FROZEN" -> "-fx-text-fill: #93c5fd; -fx-background-color: rgba(59,130,246,0.18);";
                case "UNPAID" -> "-fx-text-fill: #fcd34d; -fx-background-color: rgba(245,158,11,0.18);";
                case "EXPIRED" -> "-fx-text-fill: #fca5a5; -fx-background-color: rgba(239,68,68,0.18);";
                default -> "-fx-text-fill: #cbd5e1; -fx-background-color: rgba(148,163,184,0.18);";
            };
        }
        Label pill = new Label(t.apply("status." + status));
        pill.setAlignment(Pos.CENTER);
        pill.setMinWidth(QR_SIZE + 12);
        pill.setPrefWidth(QR_SIZE + 12);
        pill.setStyle(colors + " -fx-font-size: 11px; -fx-font-weight: bold; -fx-padding: 4 0 4 0;"
                + " -fx-background-radius: 999;");
        return pill;
    }

    private boolean isSessionBased(GymRepository.MemberRow member) {
        return member.subscriptionId() != 0 && "SESSION_BASED".equals(member.planType());
    }

    private String validity(GymRepository.MemberRow member) {
        if (member.subscriptionId() == 0) {
            return "\u2014";
        }
        String value = isSessionBased(member) ? member.remaining() : member.endDate();
        return value == null || value.isBlank() || "-".equals(value.trim()) ? "\u2014" : value;
    }

    private String planLine(GymRepository.MemberRow member) {
        if (member.subscriptionId() == 0) {
            return t.apply("status.NONE");
        }
        String activity = arabic ? member.activityArabic() : member.activityEnglish();
        String plan = member.plan() == null ? "" : member.plan();
        return activity == null || activity.isBlank() ? plan : plan + "  \u2022  " + activity;
    }

    private static String initials(String fullName) {
        StringBuilder result = new StringBuilder();
        if (fullName != null) {
            String[] words = fullName.trim().split("\\s+");
            for (int index = 0; index < Math.min(2, words.length); index++) {
                if (!words[index].isEmpty()) {
                    result.appendCodePoint(words[index].codePointAt(0));
                }
            }
        }
        return result.isEmpty() ? "?" : result.toString().toUpperCase();
    }

    private Label text(String value, String style) {
        Label label = new Label(value == null ? "" : value);
        label.setStyle(style);
        label.setWrapText(true);
        return label;
    }
}
