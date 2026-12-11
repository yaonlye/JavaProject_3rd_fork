package com.gym.system.controller.page;

import com.gym.system.controller.CardDesignDialog;
import com.gym.system.controller.DocumentPreview;
import com.gym.system.controller.helper.CardDocumentFactory;
import com.gym.system.controller.helper.PageContext;
import com.gym.system.controller.helper.TableFactory;
import com.gym.system.dao.GymRepository;
import com.gym.system.service.MemberService;
import com.gym.system.util.BatchImagePrinter;
import com.gym.system.util.CardDesign;
import com.gym.system.util.CardDesignStore;
import com.gym.system.util.ImageFiles;
import com.gym.system.util.QrCodeService;
import com.google.zxing.WriterException;
import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * "Member cards" section: find members, customise the card design, set member photos, preview the card
 * (front and back), print one card or many on A4 sheets.
 */
public class CardsPage {
    private static final List<String> STATUS_FILTERS = List.of("ALL", "ACTIVE", "FROZEN", "UNPAID", "EXPIRED", "NONE");

    private final MemberService memberService;
    private final PageContext ctx;
    private final CardDesignStore store = new CardDesignStore();
    private CardDesign design = store.load();
    private CardDocumentFactory cards;

    public CardsPage(MemberService memberService, PageContext ctx) {
        this.memberService = memberService;
        this.ctx = ctx;
        rebuildFactory();
    }

    private void rebuildFactory() {
        this.cards = new CardDocumentFactory(ctx.tFunction(), ctx.isArabic(), design, store);
    }

    public Node render() throws SQLException {
        VBox content = new VBox(12);
        content.setPadding(new Insets(20, 28, 28, 28));
        content.getStyleClass().add("page-content");

        TextField search = new TextField();
        search.setPromptText(ctx.t("members.search"));
        ComboBox<String> statusFilter = new ComboBox<>(FXCollections.observableArrayList(
                ctx.t("common.all"), ctx.t("status.ACTIVE"), ctx.t("status.FROZEN"),
                ctx.t("status.UNPAID"), ctx.t("status.EXPIRED"), ctx.t("status.NONE")));
        statusFilter.getSelectionModel().selectFirst();
        Button designBtn = new Button("\uD83C\uDFA8 " + ctx.t("cards.customize"));
        designBtn.getStyleClass().add("primary-button");
        HBox toolbar = new HBox(10, search, statusFilter, designBtn);
        HBox.setHgrow(search, Priority.ALWAYS);

        TableView<GymRepository.MemberRow> table = TableFactory.createTable(ctx.t("table.empty"));
        FilteredList<GymRepository.MemberRow> filtered =
                new FilteredList<>(FXCollections.observableArrayList(memberService.getAllMembers()), row -> true);
        table.setItems(filtered);
        table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        table.setMinHeight(180);
        table.getStyleClass().add("members-table");
        TableFactory.addColumn(table, ctx.t("members.name"), GymRepository.MemberRow::fullName, 1.6);
        TableFactory.addColumn(table, ctx.t("members.phone"), GymRepository.MemberRow::phone, 1.3);
        TableFactory.addColumn(table, ctx.t("cards.memberNo"), row -> QrCodeService.memberCode(row.id()), 1.0);
        TableFactory.addColumn(table, ctx.t("members.left"), GymRepository.MemberRow::validity, 1.1);
        TableFactory.addColumn(table, ctx.t("members.status"), row -> ctx.t("status." + row.status()), 1.0);
        table.getColumns().forEach(column -> column.setMinWidth(70));

        Runnable updateFilter = () -> {
            String query = search.getText() == null ? "" : search.getText().trim().toLowerCase();
            String status = STATUS_FILTERS.get(Math.max(0, statusFilter.getSelectionModel().getSelectedIndex()));
            filtered.setPredicate(member -> {
                boolean matchesQuery = query.isEmpty()
                        || member.fullName().toLowerCase().contains(query)
                        || member.phone().toLowerCase().contains(query)
                        || member.email().toLowerCase().contains(query)
                        || member.plan().toLowerCase().contains(query)
                        || QrCodeService.memberCode(member.id()).toLowerCase().contains(query);
                return matchesQuery && ("ALL".equals(status) || status.equals(member.status()));
            });
        };
        search.textProperty().addListener((obs, oldValue, newValue) -> updateFilter.run());
        statusFilter.valueProperty().addListener((obs, oldValue, newValue) -> updateFilter.run());

        // ---- Preview pane ----
        Label hint = new Label(ctx.t("cards.selectHint"));
        hint.setWrapText(true);
        hint.getStyleClass().add("muted-label");
        StackPane previewHolder = new StackPane(hint);
        previewHolder.setMinHeight(240);

        CheckBox includeBack = new CheckBox(ctx.t("cards.includeBack"));
        HBox options = new HBox(16, includeBack);
        options.setAlignment(Pos.CENTER);

        Button printBtn = new Button("\uD83D\uDDA8 " + ctx.t("cards.previewPrint"));
        printBtn.getStyleClass().add("primary-button");
        printBtn.setMaxWidth(Double.MAX_VALUE);
        Button backBtn = new Button(ctx.t("cards.backPreview"));
        backBtn.setMaxWidth(Double.MAX_VALUE);
        HBox singleRow = new HBox(8, printBtn, backBtn);
        HBox.setHgrow(printBtn, Priority.ALWAYS);
        HBox.setHgrow(backBtn, Priority.ALWAYS);

        Button photoBtn = new Button("\uD83D\uDCF7 " + ctx.t("cards.setPhoto"));
        photoBtn.setMaxWidth(Double.MAX_VALUE);
        Button removePhotoBtn = new Button(ctx.t("cards.removePhoto"));
        removePhotoBtn.setMaxWidth(Double.MAX_VALUE);
        HBox photoRow = new HBox(8, photoBtn, removePhotoBtn);
        HBox.setHgrow(photoBtn, Priority.ALWAYS);
        HBox.setHgrow(removePhotoBtn, Priority.ALWAYS);

        Button printSelectedBtn = new Button();
        printSelectedBtn.setMaxWidth(Double.MAX_VALUE);
        Button printAllBtn = new Button();
        printAllBtn.setMaxWidth(Double.MAX_VALUE);
        HBox batchRow = new HBox(8, printSelectedBtn, printAllBtn);
        HBox.setHgrow(printSelectedBtn, Priority.ALWAYS);
        HBox.setHgrow(printAllBtn, Priority.ALWAYS);

        VBox previewPane = new VBox(12, previewHolder, options, singleRow, photoRow, batchRow);
        previewPane.setAlignment(Pos.TOP_CENTER);
        previewPane.setPadding(new Insets(16));
        previewPane.setMinWidth(392);
        previewPane.setPrefWidth(392);
        previewPane.setMaxWidth(392);
        previewPane.getStyleClass().add("detail-card");

        Runnable refreshPreview = () -> {
            GymRepository.MemberRow selected = table.getSelectionModel().getSelectedItem();
            if (selected == null) {
                previewHolder.getChildren().setAll(hint);
                return;
            }
            try {
                Image image = render(cards.memberCard(selected));
                ImageView view = new ImageView(image);
                view.setFitWidth(image.getWidth() / CardDocumentFactory.SCALE);
                view.setPreserveRatio(true);
                view.setSmooth(true);
                previewHolder.getChildren().setAll(view);
            } catch (WriterException | RuntimeException exception) {
                previewHolder.getChildren().setAll(hint);
                ctx.showError().accept(ctx.t("doc.renderFailed") + "\n" + exception.getMessage());
            }
        };
        Runnable refreshButtons = () -> {
            int selectedCount = table.getSelectionModel().getSelectedItems().size();
            boolean single = selectedCount == 1;
            printBtn.setDisable(table.getSelectionModel().getSelectedItem() == null);
            photoBtn.setDisable(!single);
            removePhotoBtn.setDisable(!single);
            printSelectedBtn.setText(ctx.t("cards.printSelected", String.valueOf(selectedCount)));
            printSelectedBtn.setDisable(selectedCount == 0);
            printAllBtn.setText(ctx.t("cards.printAll", String.valueOf(filtered.size())));
            printAllBtn.setDisable(filtered.isEmpty());
        };
        refreshButtons.run();

        table.getSelectionModel().getSelectedItems().addListener(
                (javafx.beans.Observable observable) -> {
                    refreshPreview.run();
                    refreshButtons.run();
                });
        filtered.addListener((javafx.beans.Observable observable) -> refreshButtons.run());

        designBtn.setOnAction(event -> {
            GymRepository.MemberRow selected = table.getSelectionModel().getSelectedItem();
            GymRepository.MemberRow sample = selected != null ? selected : CardDesignDialog.sampleMember(ctx.isArabic());
            Optional<CardDesign> result = CardDesignDialog.show(design, store, sample, ctx.isDarkMode(),
                    ctx.isArabic(), ctx.tFunction());
            result.ifPresent(newDesign -> {
                try {
                    design = store.save(newDesign);
                    rebuildFactory();
                    refreshPreview.run();
                } catch (IOException | RuntimeException exception) {
                    ctx.showError().accept(ctx.t("cards.designSaveFailed") + "\n" + exception.getMessage());
                }
            });
        });
        photoBtn.setOnAction(event -> {
            GymRepository.MemberRow selected = table.getSelectionModel().getSelectedItem();
            if (selected == null || table.getSelectionModel().getSelectedItems().size() != 1) {
                return;
            }
            FileChooser chooser = new FileChooser();
            chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(ctx.t("cards.imageFiles"),
                    "*.png", "*.jpg", "*.jpeg", "*.gif", "*.bmp"));
            File file = chooser.showOpenDialog(photoBtn.getScene().getWindow());
            if (file == null) {
                return;
            }
            try {
                store.savePhoto(selected.id(), file);
                refreshPreview.run();
            } catch (IOException | RuntimeException exception) {
                ctx.showError().accept(ctx.t("cards.photoFailed") + "\n" + exception.getMessage());
            }
        });
        removePhotoBtn.setOnAction(event -> {
            GymRepository.MemberRow selected = table.getSelectionModel().getSelectedItem();
            if (selected == null || table.getSelectionModel().getSelectedItems().size() != 1) {
                return;
            }
            try {
                store.deletePhoto(selected.id());
                refreshPreview.run();
            } catch (IOException | RuntimeException exception) {
                ctx.showError().accept(ctx.t("cards.photoFailed") + "\n" + exception.getMessage());
            }
        });

        printBtn.setOnAction(event -> openPreview(table.getSelectionModel().getSelectedItem()));
        table.setOnMouseClicked(event -> {
            if (event.getButton() == MouseButton.PRIMARY && event.getClickCount() == 2) {
                openPreview(table.getSelectionModel().getSelectedItem());
            }
        });
        backBtn.setOnAction(event -> {
            try {
                DocumentPreview.show(ctx.t("cards.backPreview"), render(cards.cardBack()),
                        "member-card-back", ctx.isDarkMode(), ctx.isArabic(), ctx.tFunction(),
                        (message, exception) -> ctx.showError().accept(message));
            } catch (RuntimeException exception) {
                ctx.showError().accept(ctx.t("doc.renderFailed") + "\n" + exception.getMessage());
            }
        });
        printSelectedBtn.setOnAction(event -> printSheets(new ArrayList<>(table.getSelectionModel().getSelectedItems()),
                includeBack.isSelected(), printSelectedBtn));
        printAllBtn.setOnAction(event -> printSheets(new ArrayList<>(filtered),
                includeBack.isSelected(), printAllBtn));

        HBox body = new HBox(14, table, previewPane);
        HBox.setHgrow(table, Priority.ALWAYS);
        content.getChildren().addAll(toolbar, body);
        VBox.setVgrow(body, Priority.ALWAYS);
        return content;
    }

    private void openPreview(GymRepository.MemberRow member) {
        if (member == null) {
            return;
        }
        try {
            DocumentPreview.show(ctx.t("card.dialogTitle"), render(cards.memberCard(member)),
                    "member-card-" + QrCodeService.memberCode(member.id()), ctx.isDarkMode(), ctx.isArabic(),
                    ctx.tFunction(), (message, exception) -> ctx.showError().accept(message));
        } catch (WriterException | RuntimeException exception) {
            ctx.showError().accept(ctx.t("doc.renderFailed") + "\n" + exception.getMessage());
        }
    }

    private void printSheets(List<GymRepository.MemberRow> members, boolean withBack, Node anchor) {
        if (members.isEmpty()) {
            ctx.showInfo().accept(ctx.t("cards.nothingToPrint"));
            return;
        }
        try {
            List<Image> pages = new ArrayList<>();
            for (Parent page : cards.frontPages(members)) {
                pages.add(render(page));
            }
            if (withBack) {
                pages.add(render(cards.backPage()));
            }
            BatchImagePrinter.print(anchor.getScene().getWindow(), pages, CardDocumentFactory.SCALE);
        } catch (IllegalStateException exception) {
            ctx.showError().accept(ctx.t("print.failed"));
        } catch (WriterException | RuntimeException exception) {
            ctx.showError().accept(ctx.t("doc.renderFailed") + "\n" + exception.getMessage());
        }
    }

    private Image render(Parent document) {
        return ImageFiles.render(document, CardDocumentFactory.SCALE);
    }
}
