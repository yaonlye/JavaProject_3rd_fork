package com.gym.system.controller;

import com.gym.system.controller.helper.AppearanceHelper;
import com.gym.system.controller.helper.CardDocumentFactory;
import com.gym.system.controller.helper.WindowChrome;
import com.gym.system.dao.GymRepository;
import com.gym.system.util.CardDesign;
import com.gym.system.util.CardDesignStore;
import com.gym.system.util.ImageFiles;
import com.gym.system.util.StyledQr;
import com.google.zxing.WriterException;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import javafx.stage.Screen;

import java.io.File;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** Lets the club control every part of the membership card, with a live front/back preview. */
public final class CardDesignDialog {
    private CardDesignDialog() {
    }

    /** A made-up member used for the preview when nobody is selected. */
    public static GymRepository.MemberRow sampleMember(boolean arabic) {
        return new GymRepository.MemberRow(1, arabic ? "محمد أحمد" : "John Smith", "01000000000", "", "", "",
                "Gold", "ACTIVE", 1, "TIME_BASED", "كمال أجسام", "Bodybuilding", "2026-01-01", "2026-12-31",
                "-", 0, "PAID", 0, "", 0, "", "");
    }

    public static Optional<CardDesign> show(CardDesign current, CardDesignStore store,
            GymRepository.MemberRow sample, boolean darkMode, boolean arabic, Function<String, String> t) {
        Dialog<CardDesign> dialog = new Dialog<>();
        String title = t.apply("cards.designTitle");
        dialog.setTitle(title);
        ButtonType saveType = new ButtonType(t.apply("cards.save"), ButtonBar.ButtonData.OK_DONE);
        ButtonType resetType = new ButtonType(t.apply("cards.reset"), ButtonBar.ButtonData.LEFT);
        ButtonType cancelType = new ButtonType(t.apply("cards.cancel"), ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(saveType, resetType, cancelType);
        WindowChrome.decorateDialog(dialog, title);

        // ---- Controls ----
        TextField clubName = new TextField();
        clubName.setPromptText(t.apply("app.club"));
        String[] logo = {""};
        Label logoLabel = new Label();
        logoLabel.getStyleClass().add("muted-label");
        Button chooseLogo = new Button(t.apply("cards.chooseLogo"));
        Button removeLogo = new Button(t.apply("cards.removeLogo"));
        HBox logoButtons = new HBox(8, chooseLogo, removeLogo);

        ComboBox<String> theme = new ComboBox<>();
        for (String key : CardDesign.THEMES) {
            theme.getItems().add(t.apply("cards.theme." + key));
        }
        theme.setMaxWidth(Double.MAX_VALUE);
        ColorPicker accent = new ColorPicker();
        accent.setMaxWidth(Double.MAX_VALUE);

        ComboBox<String> qrStyle = new ComboBox<>();
        for (String key : CardDesign.QR_STYLES) {
            qrStyle.getItems().add(t.apply("cards.qr." + key));
        }
        qrStyle.setMaxWidth(Double.MAX_VALUE);
        ColorPicker qrColor = new ColorPicker();
        qrColor.setMaxWidth(Double.MAX_VALUE);
        Label qrWarning = new Label(t.apply("cards.qrTooLight"));
        qrWarning.setWrapText(true);
        qrWarning.getStyleClass().addAll("scan-result", "scan-error");
        qrWarning.setManaged(false);
        qrWarning.setVisible(false);

        CheckBox showPhoto = new CheckBox(t.apply("cards.show.photo"));
        CheckBox showPlan = new CheckBox(t.apply("cards.show.plan"));
        CheckBox showMemberNo = new CheckBox(t.apply("cards.show.memberNo"));
        CheckBox showValidity = new CheckBox(t.apply("cards.show.validity"));
        CheckBox showStatus = new CheckBox(t.apply("cards.show.status"));
        CheckBox showLogoFront = new CheckBox(t.apply("cards.show.logoFront"));

        Supplier<CardDesign> draft = () -> new CardDesign(clubName.getText(), logo[0],
                CardDesign.THEMES.get(Math.max(0, theme.getSelectionModel().getSelectedIndex())),
                CardDesign.toHex(accent.getValue()),
                CardDesign.QR_STYLES.get(Math.max(0, qrStyle.getSelectionModel().getSelectedIndex())),
                CardDesign.toHex(qrColor.getValue()), showPhoto.isSelected(), showPlan.isSelected(),
                showMemberNo.isSelected(), showValidity.isSelected(), showStatus.isSelected(),
                showLogoFront.isSelected());

        // ---- Preview ----
        ImageView frontView = new ImageView();
        ImageView backView = new ImageView();
        Label previewError = new Label();
        previewError.setWrapText(true);
        previewError.getStyleClass().addAll("scan-result", "scan-error");
        previewError.setManaged(false);
        previewError.setVisible(false);
        VBox previewColumn = new VBox(8, sectionTitle(t.apply("cards.preview.front")), frontView,
                sectionTitle(t.apply("cards.preview.back")), backView, previewError);
        previewColumn.setAlignment(Pos.TOP_CENTER);
        previewColumn.setMinWidth(380);

        boolean[] loading = {true};
        Runnable refresh = () -> {
            if (loading[0]) {
                return;
            }
            CardDesign design = draft.get();
            logoLabel.setText(logo[0].isBlank() ? t.apply("cards.noLogo") : Path.of(logo[0]).getFileName().toString());
            removeLogo.setDisable(logo[0].isBlank());
            boolean tooLight = !StyledQr.isScannable(qrColor.getValue());
            qrWarning.setManaged(tooLight);
            qrWarning.setVisible(tooLight);
            try {
                CardDocumentFactory factory = new CardDocumentFactory(t, arabic, design, store);
                setImage(frontView, ImageFiles.render(factory.memberCard(sample), CardDocumentFactory.SCALE));
                setImage(backView, ImageFiles.render(factory.cardBack(), CardDocumentFactory.SCALE));
                previewError.setManaged(false);
                previewError.setVisible(false);
            } catch (WriterException | RuntimeException exception) {
                previewError.setText(t.apply("doc.renderFailed"));
                previewError.setManaged(true);
                previewError.setVisible(true);
            }
        };

        Consumer<CardDesign> load = design -> {
            loading[0] = true;
            clubName.setText(design.clubName());
            logo[0] = design.logoPath();
            theme.getSelectionModel().select(CardDesign.THEMES.indexOf(design.theme()));
            accent.setValue(Color.web(design.accent()));
            qrStyle.getSelectionModel().select(CardDesign.QR_STYLES.indexOf(design.qrStyle()));
            qrColor.setValue(Color.web(design.qrColor()));
            showPhoto.setSelected(design.showPhoto());
            showPlan.setSelected(design.showPlan());
            showMemberNo.setSelected(design.showMemberNo());
            showValidity.setSelected(design.showValidity());
            showStatus.setSelected(design.showStatus());
            showLogoFront.setSelected(design.showLogoFront());
            loading[0] = false;
            refresh.run();
        };

        clubName.textProperty().addListener((obs, oldValue, newValue) -> refresh.run());
        theme.valueProperty().addListener((obs, oldValue, newValue) -> refresh.run());
        accent.valueProperty().addListener((obs, oldValue, newValue) -> refresh.run());
        qrStyle.valueProperty().addListener((obs, oldValue, newValue) -> refresh.run());
        qrColor.valueProperty().addListener((obs, oldValue, newValue) -> refresh.run());
        for (CheckBox box : new CheckBox[] {showPhoto, showPlan, showMemberNo, showValidity, showStatus,
                showLogoFront}) {
            box.selectedProperty().addListener((obs, oldValue, newValue) -> refresh.run());
        }

        chooseLogo.setOnAction(event -> {
            FileChooser chooser = new FileChooser();
            chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(t.apply("cards.imageFiles"),
                    "*.png", "*.jpg", "*.jpeg", "*.gif", "*.bmp"));
            File file = chooser.showOpenDialog(dialog.getDialogPane().getScene().getWindow());
            if (file != null) {
                logo[0] = file.getAbsolutePath();
                refresh.run();
            }
        });
        removeLogo.setOnAction(event -> {
            logo[0] = "";
            refresh.run();
        });

        // ---- Layout ----
        VBox controls = new VBox(16,
                section(t.apply("cards.sec.club"), labeled(t.apply("cards.clubName"), clubName),
                        labeled(t.apply("cards.logo"), new VBox(6, logoLabel, logoButtons))),
                section(t.apply("cards.sec.colors"), labeled(t.apply("cards.theme"), theme),
                        labeled(t.apply("cards.accent"), accent)),
                section(t.apply("cards.sec.qr"), labeled(t.apply("cards.qrStyle"), qrStyle),
                        labeled(t.apply("cards.qrColor"), qrColor), qrWarning),
                section(t.apply("cards.sec.show"), showPhoto, showPlan, showMemberNo, showValidity, showStatus,
                        showLogoFront));
        controls.setPadding(new Insets(4, 12, 4, 4));
        controls.setPrefWidth(310);
        double available = Screen.getPrimary().getVisualBounds().getHeight() - 250;
        ScrollPane controlScroll = new ScrollPane(controls);
        controlScroll.getStyleClass().add("form-scroll");
        controlScroll.setFitToWidth(true);
        controlScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        controlScroll.setPrefViewportHeight(Math.min(560, Math.max(available, 320)));
        controlScroll.setPrefViewportWidth(330);

        ScrollPane previewScroll = new ScrollPane(previewColumn);
        previewScroll.getStyleClass().addAll("form-scroll", "document-scroll");
        previewScroll.setFitToWidth(true);
        previewScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        previewScroll.setPrefViewportHeight(Math.min(560, Math.max(available, 320)));
        previewScroll.setPrefViewportWidth(400);

        HBox content = new HBox(18, controlScroll, previewScroll);
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getStylesheets().add(
                CardDesignDialog.class.getResource("/com/gym/system/views/css/style.css").toExternalForm());
        if (darkMode) {
            dialog.getDialogPane().getStyleClass().add("dark-dialog");
        }
        AppearanceHelper.applyAccent(dialog.getDialogPane(), darkMode);
        dialog.getDialogPane().setNodeOrientation(
                arabic ? NodeOrientation.RIGHT_TO_LEFT : NodeOrientation.LEFT_TO_RIGHT);

        Button resetButton = (Button) dialog.getDialogPane().lookupButton(resetType);
        resetButton.addEventFilter(ActionEvent.ACTION, event -> {
            event.consume();
            load.accept(CardDesign.defaults());
        });
        dialog.setResultConverter(button -> button == saveType ? draft.get() : null);

        load.accept(current);
        return dialog.showAndWait();
    }

    private static void setImage(ImageView view, Image image) {
        view.setImage(image);
        view.setFitWidth(image.getWidth() / CardDocumentFactory.SCALE);
        view.setPreserveRatio(true);
        view.setSmooth(true);
    }

    private static Label sectionTitle(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("section-title");
        return label;
    }

    private static VBox section(String title, Node... children) {
        VBox box = new VBox(8, sectionTitle(title));
        box.getChildren().addAll(children);
        return box;
    }

    private static VBox labeled(String label, Node control) {
        Label caption = new Label(label);
        caption.getStyleClass().add("muted-label");
        return new VBox(4, caption, control);
    }
}
