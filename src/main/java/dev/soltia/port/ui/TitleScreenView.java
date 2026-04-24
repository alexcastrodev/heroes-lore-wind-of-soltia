package dev.soltia.port.ui;

import dev.soltia.port.audio.LoopingMidiPlayer;
import dev.soltia.port.resources.LegacyLanguageCatalog;
import dev.soltia.port.resources.LegacyResourceRoot;
import dev.soltia.port.resources.LegacySpriteSheet;
import dev.soltia.port.resources.LegacyTextTable;
import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javafx.animation.AnimationTimer;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;

public final class TitleScreenView extends StackPane {
    public static final double VIRTUAL_WIDTH = 240;
    public static final double VIRTUAL_HEIGHT = 320;

    private static final int MAIN_MENU_START = 0;
    private static final int MAIN_MENU_LOAD = 1;
    private static final int MAIN_MENU_OPTIONS = 2;
    private static final int MAIN_MENU_INFO = 3;
    private static final int MAIN_MENU_ABOUT = 4;
    private static final int MAIN_MENU_QUIT = 5;

    private static final int[] MAIN_MENU_STRING_IDS = {3921, 3922, 3923, 3924, 3925};

    private final Canvas canvas = new Canvas(VIRTUAL_WIDTH, VIRTUAL_HEIGHT);
    private final List<String> mainMenuItems = new ArrayList<>();
    private final List<HelpTopic> helpTopics = new ArrayList<>();
    private final List<Image> uiFrameTiles = new ArrayList<>();
    private final StringBuilder statusLine = new StringBuilder();

    private enum Phase {
        LOGO_SPLASH,
        TITLE_ATTRACT,
        MAIN_MENU,
        HELP_BROWSER,
        ABOUT_OVERLAY,
        PLACEHOLDER_DIALOG,
        QUIT_CONFIRM,
        GUARDIAN_SELECT,
        OPTIONS
    }

    private Phase phase = Phase.LOGO_SPLASH;
    private BitmapFontRenderer titleFont;
    private BitmapFontRenderer bodyFont;
    private final List<Image> titleFrames = new ArrayList<>();
    private final List<Image> ornamentFrames = new ArrayList<>();
    private final Particle leftParticle = new Particle();
    private final Particle rightParticle = new Particle();
    private Image logo;

    private static final class Particle {
        double x;
        double y;
        int frame;
        double timer;
    }
    private LoopingMidiPlayer titleMusic;
    private int selectedIndex;
    private int openTopicIndex;
    private int topicScrollOffset;
    private double selectorPhase;
    private double elapsedSeconds;
    private String errorMessage;
    private String pressAnyKeyText = "Press any key.";
    private String versionText = "Versao BR 2008";
    private String placeholderMessage = "";
    private String aboutText = "";
    private String quitConfirmText = "Quer mesmo sair?";
    private int aboutScrollOffset;
    private GuardianSelectScreen guardianSelect;
    private String lastGuardianChosen;
    private OptionsScreen optionsScreen;
    private final OptionsScreen.Settings settings = new OptionsScreen.Settings();

    private record HelpTopic(String menuLabel, String title, String body) {
    }

    public TitleScreenView(LegacyResourceRoot resourceRoot) {
        Group viewport = new Group(canvas);
        viewport.scaleXProperty().bind(Bindings.min(widthProperty().divide(VIRTUAL_WIDTH), heightProperty().divide(VIRTUAL_HEIGHT)));
        viewport.scaleYProperty().bind(viewport.scaleXProperty());

        setAlignment(Pos.CENTER);
        setFocusTraversable(true);
        setStyle("-fx-background-color: radial-gradient(center 50% 35%, radius 80%, #1c2433, #05070d);");
        getChildren().add(viewport);

        loadResources(resourceRoot);
        registerInput();
        startAnimation();

        sceneProperty().addListener((observable, oldScene, newScene) -> {
            if (newScene != null) {
                Platform.runLater(this::requestFocus);
            } else {
                closeTitleMusic();
            }
        });

        render();
    }

    private void loadResources(LegacyResourceRoot resourceRoot) {
        try {
            logo = new Image(new ByteArrayInputStream(resourceRoot.readBytes("loguito.png")));
            loadFrames(titleFrames, LegacySpriteSheet.load(resourceRoot, "img/title1"));
            loadFrames(ornamentFrames, LegacySpriteSheet.load(resourceRoot, "img/title2"));
            loadFrames(uiFrameTiles, LegacySpriteSheet.load(resourceRoot, "img/uifrm"));
            titleMusic = LoopingMidiPlayer.open(resourceRoot.openStream("snd/22.mid"));

            titleFont = new BitmapFontRenderer(resourceRoot, "fonts/big");
            bodyFont = new BitmapFontRenderer(resourceRoot, "fonts/small");

            LegacyTextTable commonUi = LegacyTextTable.load(resourceRoot, "sgui/com");
            LegacyTextTable helpMenu = LegacyTextTable.load(resourceRoot, "sgui/help");
            LegacyLanguageCatalog languageCatalog = LegacyLanguageCatalog.load(resourceRoot, "lang.en-GB");

            if (commonUi.size() > 25) {
                pressAnyKeyText = languageCatalog.getString(commonUi.stringIdAt(25));
            }
            if (commonUi.size() > 39) {
                versionText = languageCatalog.getString(commonUi.stringIdAt(39));
            }

            for (int id : MAIN_MENU_STRING_IDS) {
                mainMenuItems.add(trimLabel(languageCatalog.getString(id)));
            }
            mainMenuItems.add("Sair");

            aboutText = languageCatalog.getString(3929);
            String quitPrompt = languageCatalog.getString(3919);
            if (quitPrompt != null && !quitPrompt.isBlank()) {
                int cut = quitPrompt.indexOf(';');
                quitConfirmText = cut >= 0 ? quitPrompt.substring(0, cut) : quitPrompt;
            }

            addHelpTopic(helpMenu, languageCatalog, 1, 7);
            addHelpTopic(helpMenu, languageCatalog, 2, 8);
            addHelpTopic(helpMenu, languageCatalog, 3, 9);
            addHelpTopic(helpMenu, languageCatalog, 4, 10);
            addHelpTopic(helpMenu, languageCatalog, 5, 12);

            try {
                guardianSelect = new GuardianSelectScreen(resourceRoot, titleFont, bodyFont);
            } catch (Exception guardianException) {
                guardianSelect = null;
            }

            try {
                optionsScreen = new OptionsScreen(resourceRoot, titleFont, bodyFont, settings);
            } catch (Exception optionsException) {
                optionsScreen = null;
            }

            updateStatusForMainMenu();
            resetParticle(leftParticle, true);
            resetParticle(rightParticle, false);
        } catch (Exception exception) {
            errorMessage = exception.getClass().getSimpleName() + ": " + exception.getMessage();
        }
    }

    private void resetParticle(Particle particle, boolean leftSide) {
        if (leftSide) {
            particle.x = 10 + Math.random() * (VIRTUAL_WIDTH / 2.0 - 20);
        } else {
            particle.x = (VIRTUAL_WIDTH / 2.0) + 10 + Math.random() * (VIRTUAL_WIDTH / 2.0 - 20);
        }
        particle.y = -10 - Math.random() * 40;
        particle.frame = 0;
        particle.timer = 0;
    }

    private void updateParticle(Particle particle, boolean leftSide, double delta) {
        particle.timer += delta;
        int frameStep = (int) (particle.timer * 12) & 7;
        particle.frame = frameStep;
        double horizontal = (frameStep < 4 ? 1 : -1) * (leftSide ? 1 : -1);
        particle.x += horizontal * delta * 40.0;
        particle.y += delta * 60.0;
        if (particle.y > VIRTUAL_HEIGHT + 10) {
            resetParticle(particle, leftSide);
        }
    }

    private void drawParticle(GraphicsContext gc, Particle particle, boolean leftSide) {
        if (ornamentFrames.isEmpty()) {
            return;
        }
        int spriteIndex = (particle.frame < 4 ? particle.frame : 8 - particle.frame) + (leftSide ? 0 : 5);
        spriteIndex = Math.floorMod(spriteIndex, ornamentFrames.size());
        Image frame = ornamentFrames.get(spriteIndex);
        // anchor 33 = TOP|HCENTER in J2ME
        gc.drawImage(frame, particle.x - frame.getWidth() / 2.0, particle.y);
    }

    private static String trimLabel(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replace('\n', ' ').trim();
    }

    // fonts/big atlas has only uppercase glyphs; lowercase chars render as zero-width.
    private static String bigLabel(String raw) {
        return raw == null ? "" : raw.toUpperCase(Locale.ROOT);
    }

    private void registerInput() {
        setOnKeyPressed(event -> {
            if (errorMessage != null) {
                return;
            }
            KeyCode code = event.getCode();

            switch (phase) {
                case LOGO_SPLASH, TITLE_ATTRACT -> {
                    advancePhase();
                    render();
                    event.consume();
                }
                case MAIN_MENU -> handleMainMenuKey(code, event);
                case HELP_BROWSER -> handleHelpBrowserKey(code, event);
                case ABOUT_OVERLAY -> handleAboutOverlayKey(code, event);
                case PLACEHOLDER_DIALOG -> {
                    phase = Phase.MAIN_MENU;
                    updateStatusForMainMenu();
                    render();
                    event.consume();
                }
                case QUIT_CONFIRM -> handleQuitConfirmKey(code, event);
                case GUARDIAN_SELECT -> handleGuardianSelectKey(event);
                case OPTIONS -> handleOptionsKey(event);
            }
        });
    }

    private void handleGuardianSelectKey(javafx.scene.input.KeyEvent event) {
        if (guardianSelect == null) {
            phase = Phase.MAIN_MENU;
            updateStatusForMainMenu();
            render();
            event.consume();
            return;
        }
        if (!guardianSelect.handleKey(event)) {
            return;
        }
        switch (guardianSelect.lastResult()) {
            case CONFIRMED -> {
                int chosen = guardianSelect.selectedIndex();
                String[] names = {"Hestia (Fogo)", "Ran (Agua)", "Rocky (Terra)"};
                lastGuardianChosen = names[chosen];
                guardianSelect.reset();
                openPlaceholder("Guardiao escolhido: " + lastGuardianChosen + ". Gameplay ainda nao portado.");
            }
            case CANCELLED -> {
                guardianSelect.reset();
                phase = Phase.MAIN_MENU;
                updateStatusForMainMenu();
            }
            case NONE -> {
            }
        }
        render();
    }

    private void handleMainMenuKey(KeyCode code, javafx.scene.input.KeyEvent event) {
        if (mainMenuItems.isEmpty()) {
            return;
        }
        if (code == KeyCode.UP || code == KeyCode.W) {
            selectedIndex = Math.floorMod(selectedIndex - 1, mainMenuItems.size());
            updateStatusForMainMenu();
            render();
            event.consume();
            return;
        }
        if (code == KeyCode.DOWN || code == KeyCode.S) {
            selectedIndex = Math.floorMod(selectedIndex + 1, mainMenuItems.size());
            updateStatusForMainMenu();
            render();
            event.consume();
            return;
        }
        if (code == KeyCode.ESCAPE) {
            selectedIndex = MAIN_MENU_QUIT;
            phase = Phase.QUIT_CONFIRM;
            render();
            event.consume();
            return;
        }
        if (code == KeyCode.ENTER || code == KeyCode.SPACE) {
            activateMainMenuItem();
            render();
            event.consume();
        }
    }

    private void activateMainMenuItem() {
        switch (selectedIndex) {
            case MAIN_MENU_START -> openGuardianSelect();
            case MAIN_MENU_LOAD -> openPlaceholder("Carregar ainda nao foi portado para o JavaFX.");
            case MAIN_MENU_OPTIONS -> openOptions();
            case MAIN_MENU_INFO -> openHelpBrowser();
            case MAIN_MENU_ABOUT -> openAbout();
            case MAIN_MENU_QUIT -> phase = Phase.QUIT_CONFIRM;
            default -> {
            }
        }
    }

    private void openOptions() {
        if (optionsScreen == null) {
            openPlaceholder("Opcoes nao disponiveis.");
            return;
        }
        optionsScreen.reset();
        phase = Phase.OPTIONS;
    }

    private void handleOptionsKey(javafx.scene.input.KeyEvent event) {
        if (optionsScreen == null) {
            phase = Phase.MAIN_MENU;
            updateStatusForMainMenu();
            render();
            event.consume();
            return;
        }
        if (!optionsScreen.handleKey(event)) {
            return;
        }
        if (optionsScreen.lastResult() == OptionsScreen.Result.CLOSED) {
            optionsScreen.reset();
            applyAudioSetting();
            phase = Phase.MAIN_MENU;
            updateStatusForMainMenu();
        }
        render();
    }

    private void applyAudioSetting() {
        if (titleMusic == null) {
            return;
        }
        try {
            if (settings.audioOn && !titleMusic.isRunning()) {
                titleMusic.play();
            } else if (!settings.audioOn && titleMusic.isRunning()) {
                titleMusic.stop();
            }
        } catch (Exception ignored) {
        }
    }

    private void openGuardianSelect() {
        if (guardianSelect == null) {
            openPlaceholder("Sprites de Guardiao nao disponiveis.");
            return;
        }
        guardianSelect.reset();
        phase = Phase.GUARDIAN_SELECT;
    }

    private void openPlaceholder(String message) {
        placeholderMessage = message;
        phase = Phase.PLACEHOLDER_DIALOG;
    }

    private void openHelpBrowser() {
        if (helpTopics.isEmpty()) {
            openPlaceholder("Nenhum topico de ajuda carregado.");
            return;
        }
        openTopicIndex = 0;
        topicScrollOffset = 0;
        phase = Phase.HELP_BROWSER;
    }

    private void openAbout() {
        aboutScrollOffset = 0;
        phase = Phase.ABOUT_OVERLAY;
    }

    private void handleHelpBrowserKey(KeyCode code, javafx.scene.input.KeyEvent event) {
        if (helpTopics.isEmpty()) {
            phase = Phase.MAIN_MENU;
            render();
            event.consume();
            return;
        }
        if (code == KeyCode.ESCAPE || code == KeyCode.BACK_SPACE) {
            phase = Phase.MAIN_MENU;
            updateStatusForMainMenu();
            render();
            event.consume();
            return;
        }
        if (code == KeyCode.LEFT || code == KeyCode.A) {
            openTopicIndex = Math.floorMod(openTopicIndex - 1, helpTopics.size());
            topicScrollOffset = 0;
            render();
            event.consume();
            return;
        }
        if (code == KeyCode.RIGHT || code == KeyCode.D) {
            openTopicIndex = Math.floorMod(openTopicIndex + 1, helpTopics.size());
            topicScrollOffset = 0;
            render();
            event.consume();
            return;
        }
        List<String> wrapped = currentTopicWrappedLines();
        int maxOffset = Math.max(0, wrapped.size() - topicVisibleLines());
        if ((code == KeyCode.UP || code == KeyCode.W) && topicScrollOffset > 0) {
            topicScrollOffset--;
            render();
            event.consume();
            return;
        }
        if ((code == KeyCode.DOWN || code == KeyCode.S) && topicScrollOffset < maxOffset) {
            topicScrollOffset++;
            render();
            event.consume();
        }
    }

    private void handleAboutOverlayKey(KeyCode code, javafx.scene.input.KeyEvent event) {
        if (code == KeyCode.ESCAPE || code == KeyCode.BACK_SPACE || code == KeyCode.ENTER) {
            phase = Phase.MAIN_MENU;
            updateStatusForMainMenu();
            render();
            event.consume();
            return;
        }
        List<String> wrapped = aboutWrappedLines();
        int maxOffset = Math.max(0, wrapped.size() - topicVisibleLines());
        if ((code == KeyCode.UP || code == KeyCode.W) && aboutScrollOffset > 0) {
            aboutScrollOffset--;
            render();
            event.consume();
            return;
        }
        if ((code == KeyCode.DOWN || code == KeyCode.S) && aboutScrollOffset < maxOffset) {
            aboutScrollOffset++;
            render();
            event.consume();
        }
    }

    private void handleQuitConfirmKey(KeyCode code, javafx.scene.input.KeyEvent event) {
        if (code == KeyCode.ENTER || code == KeyCode.Y) {
            Platform.exit();
            event.consume();
            return;
        }
        if (code == KeyCode.ESCAPE || code == KeyCode.N || code == KeyCode.BACK_SPACE) {
            phase = Phase.MAIN_MENU;
            updateStatusForMainMenu();
            render();
            event.consume();
        }
    }

    private void startAnimation() {
        AnimationTimer timer = new AnimationTimer() {
            private long lastFrameNanos = -1L;

            @Override
            public void handle(long now) {
                if (lastFrameNanos < 0L) {
                    lastFrameNanos = now;
                    return;
                }
                double deltaSeconds = (now - lastFrameNanos) / 1_000_000_000.0;
                lastFrameNanos = now;
                elapsedSeconds += deltaSeconds;
                selectorPhase = (selectorPhase + deltaSeconds * 2.2) % (Math.PI * 2);
                if (phase == Phase.TITLE_ATTRACT) {
                    updateParticle(leftParticle, true, deltaSeconds);
                    updateParticle(rightParticle, false, deltaSeconds);
                }
                if (phase == Phase.LOGO_SPLASH && elapsedSeconds >= 2.4) {
                    advancePhase();
                }
                render();
            }
        };
        timer.start();
    }

    private void render() {
        GraphicsContext gc = canvas.getGraphicsContext2D();
        Color background = switch (phase) {
            case MAIN_MENU, HELP_BROWSER, ABOUT_OVERLAY, PLACEHOLDER_DIALOG, QUIT_CONFIRM,
                GUARDIAN_SELECT, OPTIONS -> Color.rgb(0x3F, 0x1F, 0x3F);
            default -> Color.WHITE;
        };
        gc.setFill(background);
        gc.fillRect(0, 0, VIRTUAL_WIDTH, VIRTUAL_HEIGHT);

        if (errorMessage != null) {
            gc.setFill(Color.web("#a11b1b"));
            gc.fillText("Falha ao carregar assets", 18, 34);
            gc.fillText(errorMessage, 18, 54);
            return;
        }

        switch (phase) {
            case LOGO_SPLASH -> renderLogoSplash(gc);
            case TITLE_ATTRACT -> renderTitleAttract(gc);
            case MAIN_MENU -> renderMainMenu(gc);
            case HELP_BROWSER -> {
                renderMainMenu(gc);
                renderHelpBrowserOverlay(gc);
            }
            case ABOUT_OVERLAY -> {
                renderMainMenu(gc);
                renderAboutOverlay(gc);
            }
            case PLACEHOLDER_DIALOG -> {
                renderMainMenu(gc);
                renderDialogOverlay(gc, placeholderMessage, "Pressione qualquer tecla");
            }
            case QUIT_CONFIRM -> {
                renderMainMenu(gc);
                renderDialogOverlay(gc, quitConfirmText, "ENTER confirma  ESC cancela");
            }
            case GUARDIAN_SELECT -> {
                if (guardianSelect != null) {
                    guardianSelect.render(gc, VIRTUAL_WIDTH, VIRTUAL_HEIGHT, selectorPhase);
                } else {
                    renderMainMenu(gc);
                }
            }
            case OPTIONS -> {
                if (optionsScreen != null) {
                    optionsScreen.render(gc, VIRTUAL_WIDTH, VIRTUAL_HEIGHT, selectorPhase);
                } else {
                    renderMainMenu(gc);
                }
            }
        }
    }

    private void renderLogoSplash(GraphicsContext gc) {
        if (logo == null) {
            renderTitleAttract(gc);
            return;
        }

        double slide = Math.min(1.0, elapsedSeconds / 1.0);
        double overshoot = Math.sin(Math.min(1.0, elapsedSeconds / 2.2) * Math.PI) * 8.0;
        double targetY = 110;
        double startY = -logo.getHeight() - 24;
        double logoY = startY + ((targetY - startY) * slide) + overshoot;
        double logoX = Math.round((VIRTUAL_WIDTH - logo.getWidth()) / 2.0);
        gc.drawImage(logo, logoX, logoY);

        if (bodyFont != null && elapsedSeconds > 1.0 && ((int) (elapsedSeconds * 3) % 2 == 0)) {
            double textX = Math.round((VIRTUAL_WIDTH - bodyFont.measureText(pressAnyKeyText)) / 2.0);
            bodyFont.drawText(gc, pressAnyKeyText, textX, 266);
        }
    }

    private void renderTitleAttract(GraphicsContext gc) {
        // Matches J2ME bg.java case 1: white background, logo composed of title1[2], title1[3], title1[4].
        double baseX = (VIRTUAL_WIDTH / 2.0) - 60;
        double baseY = (VIRTUAL_HEIGHT / 2.0) - 68;
        if (titleFrames.size() > 2) {
            gc.drawImage(titleFrames.get(2), baseX, baseY + 25);
        }
        if (titleFrames.size() > 3) {
            gc.drawImage(titleFrames.get(3), baseX + 52, baseY + 25);
        }
        if (titleFrames.size() > 4) {
            gc.drawImage(titleFrames.get(4), baseX + 93, baseY + 2);
        }

        drawParticle(gc, leftParticle, true);
        drawParticle(gc, rightParticle, false);

        if (bodyFont != null) {
            if (((int) (elapsedSeconds * 2.5) % 2) == 0) {
                double promptX = Math.round((VIRTUAL_WIDTH - bodyFont.measureText(pressAnyKeyText)) / 2.0);
                bodyFont.drawText(gc, pressAnyKeyText, promptX, VIRTUAL_HEIGHT - 45);
            }
            double versionX = VIRTUAL_WIDTH - bodyFont.measureText(versionText) - 4;
            bodyFont.drawText(gc, versionText, versionX, VIRTUAL_HEIGHT - 14);
        }
    }

    private void renderMainMenu(GraphicsContext gc) {
        // Matches J2ME bf.java: scroll panel at (var_int_a, b) = (screenW/2 - 100, screenH/2 - 122),
        // interior width ~201px. Menu items drawn with bitmap font at (panelX + 201)/2, row Y = b + 35 + 14 + i*16.
        double panelX = (VIRTUAL_WIDTH / 2.0) - 100;
        double panelY = (VIRTUAL_HEIGHT / 2.0) - 122;
        double innerWidth = 201;
        int rows = Math.max(mainMenuItems.size(), 5);
        double panelHeight = 35 + (rows * 16) + 12;
        drawUiFrame(gc, panelX, panelY, innerWidth, panelHeight);

        double rowBaseY = panelY + 35 + 14;
        if (titleFont != null) {
            for (int index = 0; index < mainMenuItems.size(); index++) {
                double rowY = rowBaseY + (index * 16);
                boolean selected = index == selectedIndex;
                String label = bigLabel(mainMenuItems.get(index));
                double textX = Math.round(panelX + ((innerWidth - titleFont.measureText(label)) / 2.0));
                titleFont.drawText(gc, label, textX, rowY);
                if (selected) {
                    // Cursor highlight: underline bar pulsating beneath the active row.
                    double pulse = 0.5 + (Math.sin(selectorPhase) * 0.5);
                    gc.setFill(Color.color(0.78, 0.12, 0.12, 0.55 + pulse * 0.35));
                    double barW = titleFont.measureText(label) + 16;
                    gc.fillRect(textX - 8, rowY + 10, barW, 3);
                }
            }
        }

        if (bodyFont != null) {
            // J2ME renders "Ok" / "Exit" soft-keys at the bottom corners via bh.a(..., var_char_arr_d, var_char_arr_c).
            bodyFont.drawText(gc, "Ok", 4, VIRTUAL_HEIGHT - 12);
            String exit = "Exit";
            bodyFont.drawText(gc, exit, VIRTUAL_WIDTH - bodyFont.measureText(exit) - 4, VIRTUAL_HEIGHT - 12);
        }
    }

    private void renderHelpBrowserOverlay(GraphicsContext gc) {
        gc.setFill(Color.color(0.0, 0.0, 0.0, 0.55));
        gc.fillRect(0, 0, VIRTUAL_WIDTH, VIRTUAL_HEIGHT);

        double x = 12;
        double y = 28;
        double width = VIRTUAL_WIDTH - 24;
        double height = 268;
        drawUiFrame(gc, x, y, width, height);

        HelpTopic topic = helpTopics.get(openTopicIndex);
        if (titleFont != null) {
            String heading = bigLabel(topic.title());
            double titleX = Math.round(x + ((width - titleFont.measureText(heading)) / 2.0));
            titleFont.drawText(gc, heading, titleX, y + 12);
        }

        if (bodyFont != null) {
            List<String> wrappedLines = currentTopicWrappedLines();
            int visibleLines = topicVisibleLines();
            int lastLine = Math.min(wrappedLines.size(), topicScrollOffset + visibleLines);
            double lineY = y + 40;
            for (int index = topicScrollOffset; index < lastLine; index++) {
                bodyFont.drawText(gc, wrappedLines.get(index), x + 14, lineY);
                lineY += bodyFont.lineAdvance();
            }

            renderScrollBar(gc, x + width - 10, y + 40, 4, bodyFont.lineAdvance() * visibleLines,
                wrappedLines.size(), visibleLines, topicScrollOffset);

            String footer = wrappedLines.size() > visibleLines
                ? "LEFT/RIGHT troca  UP/DOWN rola"
                : "LEFT/RIGHT troca  ESC fecha";
            bodyFont.drawText(gc, footer, x + 14, y + height - 22);

            String page = (openTopicIndex + 1) + "/" + helpTopics.size();
            bodyFont.drawText(gc, page, x + width - bodyFont.measureText(page) - 12, y + height - 22);
        }
    }

    private void renderAboutOverlay(GraphicsContext gc) {
        gc.setFill(Color.color(0.0, 0.0, 0.0, 0.55));
        gc.fillRect(0, 0, VIRTUAL_WIDTH, VIRTUAL_HEIGHT);

        double x = 16;
        double y = 50;
        double width = VIRTUAL_WIDTH - 32;
        double height = 220;
        drawUiFrame(gc, x, y, width, height);

        if (titleFont != null) {
            String title = bigLabel("Sobre");
            double titleX = Math.round(x + ((width - titleFont.measureText(title)) / 2.0));
            titleFont.drawText(gc, title, titleX, y + 12);
        }

        if (bodyFont != null) {
            List<String> wrappedLines = aboutWrappedLines();
            int visibleLines = topicVisibleLines();
            int lastLine = Math.min(wrappedLines.size(), aboutScrollOffset + visibleLines);
            double lineY = y + 40;
            for (int index = aboutScrollOffset; index < lastLine; index++) {
                bodyFont.drawText(gc, wrappedLines.get(index), x + 14, lineY);
                lineY += bodyFont.lineAdvance();
            }
            renderScrollBar(gc, x + width - 10, y + 40, 4, bodyFont.lineAdvance() * visibleLines,
                wrappedLines.size(), visibleLines, aboutScrollOffset);
            bodyFont.drawText(gc, "UP/DOWN rola  ESC fecha", x + 14, y + height - 22);
        }
    }

    private void renderDialogOverlay(GraphicsContext gc, String message, String footer) {
        gc.setFill(Color.color(0.0, 0.0, 0.0, 0.6));
        gc.fillRect(0, 0, VIRTUAL_WIDTH, VIRTUAL_HEIGHT);

        double x = 24;
        double width = VIRTUAL_WIDTH - 48;
        List<String> lines = bodyFont == null ? List.of(message) : bodyFont.wrapText(message, (int) width - 28);
        double lineAdvance = bodyFont == null ? 10 : bodyFont.lineAdvance();
        double height = 52 + (lines.size() * lineAdvance);
        double y = Math.round((VIRTUAL_HEIGHT - height) / 2.0);
        drawUiFrame(gc, x, y, width, height);

        if (bodyFont != null) {
            double lineY = y + 20;
            for (String line : lines) {
                double lineX = Math.round(x + ((width - bodyFont.measureText(line)) / 2.0));
                bodyFont.drawText(gc, line, lineX, lineY);
                lineY += lineAdvance;
            }
            double footerX = Math.round(x + ((width - bodyFont.measureText(footer)) / 2.0));
            bodyFont.drawText(gc, footer, footerX, y + height - 18);
        }
    }

    private void advancePhase() {
        elapsedSeconds = 0.0;
        Phase previous = phase;
        phase = switch (phase) {
            case LOGO_SPLASH -> Phase.TITLE_ATTRACT;
            case TITLE_ATTRACT -> Phase.MAIN_MENU;
            default -> phase;
        };

        if (previous == Phase.LOGO_SPLASH && phase == Phase.TITLE_ATTRACT) {
            playTitleMusic();
        }
        if (phase == Phase.MAIN_MENU) {
            updateStatusForMainMenu();
        }
    }

    private static void loadFrames(List<Image> target, LegacySpriteSheet sheet) throws Exception {
        for (int frameIndex = 0; frameIndex < sheet.frameCount(); frameIndex++) {
            target.add(new Image(new ByteArrayInputStream(sheet.readFramePng(frameIndex))));
        }
    }

    private void addHelpTopic(
        LegacyTextTable table,
        LegacyLanguageCatalog languageCatalog,
        int menuEntryIndex,
        int bodyEntryIndex
    ) {
        if (menuEntryIndex >= table.size() || bodyEntryIndex >= table.size()) {
            return;
        }
        String menuLabel = languageCatalog.getString(table.stringIdAt(menuEntryIndex));
        String body = languageCatalog.getString(table.stringIdAt(bodyEntryIndex));
        if (menuLabel == null || menuLabel.isBlank() || body == null || body.isBlank()) {
            return;
        }
        helpTopics.add(new HelpTopic(trimLabel(menuLabel), trimLabel(menuLabel), body));
    }

    private void drawUiFrame(GraphicsContext gc, double x, double y, double width, double height) {
        if (uiFrameTiles.size() < 9) {
            gc.setFill(Color.color(1.0, 1.0, 1.0, 0.92));
            gc.fillRoundRect(x, y, width, height, 12, 12);
            gc.setStroke(Color.web("#5f6f8b"));
            gc.strokeRoundRect(x + 0.5, y + 0.5, width - 1, height - 1, 12, 12);
            return;
        }

        Image tl = uiFrameTiles.get(0);
        Image tt = uiFrameTiles.get(1);
        Image tr = uiFrameTiles.get(2);
        Image ml = uiFrameTiles.get(3);
        Image mm = uiFrameTiles.get(4);
        Image mr = uiFrameTiles.get(5);
        Image bl = uiFrameTiles.get(6);
        Image bt = uiFrameTiles.get(7);
        Image br = uiFrameTiles.get(8);

        double leftW = tl.getWidth();
        double rightW = tr.getWidth();
        double topH = tl.getHeight();
        double bottomH = bl.getHeight();
        double innerW = Math.max(8, width - leftW - rightW);
        double innerH = Math.max(8, height - topH - bottomH);

        gc.drawImage(mm, 0, 0, mm.getWidth(), mm.getHeight(), x + leftW, y + topH, innerW, innerH);
        gc.drawImage(tt, 0, 0, tt.getWidth(), tt.getHeight(), x + leftW, y, innerW, topH);
        gc.drawImage(bt, 0, 0, bt.getWidth(), bt.getHeight(), x + leftW, y + topH + innerH, innerW, bottomH);
        gc.drawImage(ml, 0, 0, ml.getWidth(), ml.getHeight(), x, y + topH, leftW, innerH);
        gc.drawImage(mr, 0, 0, mr.getWidth(), mr.getHeight(), x + leftW + innerW, y + topH, rightW, innerH);
        gc.drawImage(tl, x, y);
        gc.drawImage(tr, x + leftW + innerW, y);
        gc.drawImage(bl, x, y + topH + innerH);
        gc.drawImage(br, x + leftW + innerW, y + topH + innerH);
    }

    private List<String> currentTopicWrappedLines() {
        if (openTopicIndex < 0 || openTopicIndex >= helpTopics.size() || bodyFont == null) {
            return List.of();
        }
        return bodyFont.wrapText(helpTopics.get(openTopicIndex).body(), 180);
    }

    private List<String> aboutWrappedLines() {
        if (bodyFont == null || aboutText == null) {
            return List.of();
        }
        return bodyFont.wrapText(aboutText, 180);
    }

    private int topicVisibleLines() {
        return 10;
    }

    private void renderScrollBar(
        GraphicsContext gc,
        double x,
        double y,
        double width,
        double height,
        int totalLines,
        int visibleLines,
        int scrollOffset
    ) {
        if (totalLines <= visibleLines) {
            return;
        }
        gc.setFill(Color.color(0.12, 0.16, 0.22, 0.5));
        gc.fillRoundRect(x, y, width, height, 4, 4);

        double thumbHeight = Math.max(18, height * (visibleLines / (double) totalLines));
        double maxOffset = Math.max(1, totalLines - visibleLines);
        double progress = scrollOffset / maxOffset;
        double thumbY = y + ((height - thumbHeight) * progress);
        gc.setFill(Color.color(0.78, 0.86, 0.96, 0.9));
        gc.fillRoundRect(x, thumbY, width, thumbHeight, 4, 4);
    }

    private void updateStatusForMainMenu() {
        statusLine.setLength(0);
        if (mainMenuItems.isEmpty()) {
            return;
        }
        statusLine.append("Selecionado: ").append(mainMenuItems.get(selectedIndex));
    }

    private void playTitleMusic() {
        if (titleMusic == null) {
            return;
        }
        try {
            if (!titleMusic.isRunning()) {
                titleMusic.play();
            }
        } catch (Exception ignored) {
        }
    }

    private void closeTitleMusic() {
        if (titleMusic == null) {
            return;
        }
        try {
            titleMusic.close();
        } catch (Exception ignored) {
        } finally {
            titleMusic = null;
        }
    }
}
