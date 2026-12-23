package caribahasa;

import java.awt.Desktop;
import java.net.URI;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.web.WebView;
import javafx.stage.Stage;

public final class App extends Application {

    private static final int PORT = 3000;

    @Override
    public void start(Stage stage) {
        Thread serverThread = new Thread(() -> {
            try {
                Server.main(new String[]{String.valueOf(PORT)});
            } catch (Exception e) {
                e.printStackTrace();
                Platform.runLater(Platform::exit);
            }
        });
        serverThread.setDaemon(true);
        serverThread.start();

        // Tunggu server lokal siap mendengarkan sebelum membuka WebView
        for (int i = 0; i < 50; i++) {
            try (java.net.Socket s = new java.net.Socket("127.0.0.1", PORT)) {
                break;
            } catch (Exception ignored) {
                try { Thread.sleep(50); } catch (InterruptedException ignored2) {}
            }
        }

        WebView webView = new WebView();

        // Bar navigasi eksternal saat membuka link luar (berita, dokumentasi, dll)
        HBox externalBar = new HBox(12);
        externalBar.setStyle("-fx-background-color: #1a1a1e; -fx-padding: 8 16; -fx-alignment: center-left; -fx-border-color: #2e2e33; -fx-border-width: 0 0 1 0;");

        Button backBtn = new Button("← Kembali ke CariBahasa");
        backBtn.setStyle("-fx-background-color: #2563eb; -fx-text-fill: white; -fx-font-weight: bold; -fx-font-size: 13px; -fx-padding: 6 14; -fx-background-radius: 8; -fx-cursor: hand;");
        backBtn.setOnAction(e -> webView.getEngine().load("http://localhost:" + PORT));

        Label urlLabel = new Label();
        urlLabel.setStyle("-fx-text-fill: #9ca3af; -fx-font-size: 12px;");
        HBox.setHgrow(urlLabel, Priority.ALWAYS);

        Button openBrowserBtn = new Button("Buka di Browser ↗");
        openBrowserBtn.setStyle("-fx-background-color: #2e2e38; -fx-text-fill: #f3f3f5; -fx-font-size: 12px; -fx-padding: 6 12; -fx-background-radius: 8; -fx-cursor: hand;");
        openBrowserBtn.setOnAction(e -> {
            String cur = webView.getEngine().getLocation();
            if (cur != null && !cur.isEmpty() && Desktop.isDesktopSupported()) {
                try {
                    Desktop.getDesktop().browse(new URI(cur));
                } catch (Exception ex) {
                    ex.printStackTrace();
                }
            }
        });

        externalBar.getChildren().addAll(backBtn, urlLabel, openBrowserBtn);
        externalBar.setVisible(false);
        externalBar.setManaged(false);

        webView.getEngine().locationProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal == null) return;
            if (News.isIllegal(newVal)) {
                Platform.runLater(() -> webView.getEngine().load("http://localhost:" + PORT));
                return;
            }
            boolean isLocal = newVal.startsWith("http://localhost:" + PORT) || newVal.startsWith("http://127.0.0.1:" + PORT);
            Platform.runLater(() -> {
                externalBar.setVisible(!isLocal);
                externalBar.setManaged(!isLocal);
                urlLabel.setText(newVal);
            });
        });

        webView.getEngine().load("http://localhost:" + PORT);

        BorderPane root = new BorderPane();
        root.setTop(externalBar);
        root.setCenter(webView);

        Scene scene = new Scene(root, 1200, 800);
        scene.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.F5 || (e.isControlDown() && e.getCode() == KeyCode.R)) {
                webView.getEngine().reload();
                return;
            }
            if (e.isAltDown() && e.getCode() == KeyCode.LEFT) {
                String loc = webView.getEngine().getLocation();
                if (loc != null && !loc.startsWith("http://localhost:" + PORT)) {
                    webView.getEngine().load("http://localhost:" + PORT);
                }
            }
        });

        stage.setTitle("CariBahasa");
        stage.setScene(scene);
        stage.setOnCloseRequest(e -> {
            Platform.exit();
            System.exit(0);
        });
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
