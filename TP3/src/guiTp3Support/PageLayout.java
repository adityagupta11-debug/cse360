package guiTp3Support;

import database.Database;
import entityClasses.User;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;

/**
 * Shared TP3 page styling follows Joshua's Arial, gray background, white bordered cards and blue
 * primary actions. Controls retain stable IDs for Tp3WindowTests and keyboard labels.
 *
 * @author Kanish Garg
 */
public final class PageLayout {
  private PageLayout() {}

  public static Button button(String label, String id, Runnable action) {
    Button b = new Button(label);
    b.setId(id);
    b.setOnAction(e -> action.run());
    return b;
  }

  public static VBox field(String label, Control c) {
    Label l = new Label(label);
    l.setLabelFor(c);
    l.setStyle("-fx-font-weight:bold;");
    return new VBox(5, l, c);
  }

  public static TextArea area(String id, boolean editable) {
    TextArea a = new TextArea();
    a.setId(id);
    a.setEditable(editable);
    a.setWrapText(true);
    a.setPrefRowCount(4);
    return a;
  }

  public static void error(Label status, Exception e) {
    status.setStyle("-fx-text-fill:#cf222e;");
    status.setText(
        e instanceof IllegalArgumentException
                || e instanceof IllegalStateException
                || e instanceof SecurityException
            ? e.getMessage()
            : "The request could not be completed. Your input is kept. Please reload and retry.");
  }

  public static void success(Label status, String message) {
    status.setStyle("-fx-text-fill:#1a7f37;");
    status.setText(message);
  }

  public static void show(
      Stage stage,
      User user,
      Database db,
      String role,
      String title,
      VBox card,
      Label status,
      Runnable back) {
    Label crumb = new Label("TEAM 53 / " + role.toUpperCase(java.util.Locale.ROOT));
    crumb.setStyle("-fx-text-fill:#59636e;-fx-font-size:11;");
    Label heading = new Label(title);
    heading.setStyle("-fx-font-size:28;-fx-font-weight:bold;");
    Label account = new Label("User: " + user.getUserName());
    card.getStyleClass().add("tp3-card");
    card.setPadding(new Insets(20));
    card.setFillWidth(true);
    ScrollPane scroll = new ScrollPane(card);
    scroll.setId("tp3-scroll");
    scroll.setFitToWidth(true);
    scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
    VBox.setVgrow(scroll, Priority.ALWAYS);
    status.setId("tp3-status");
    status.setWrapText(true);
    status.setMinHeight(42);
    HBox nav = new HBox(10);
    if (back != null) nav.getChildren().add(button("Back", "tp3-back", back));
    nav.getChildren()
        .addAll(
            button(
                "Logout",
                "tp3-logout",
                () -> {
                  db.clearAuthenticatedSession();
                  guiUserLogin.ViewUserLogin.displayUserLogin(stage);
                }),
            button(
                "Quit",
                "tp3-quit",
                () -> {
                  db.closeConnection();
                  stage.close();
                }));
    VBox root = new VBox(12, crumb, heading, account, scroll, status, nav);
    root.setPadding(new Insets(30));
    Scene scene = new Scene(root, 1000, 760);
    scene.getStylesheets().add(PageLayout.class.getResource("tp3.css").toExternalForm());
    stage.setMinWidth(740);
    stage.setMinHeight(600);
    stage.setScene(scene);
    stage.setTitle("TP3 - " + title);
    stage.show();
  }
}
