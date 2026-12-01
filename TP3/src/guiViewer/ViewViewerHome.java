package guiViewer;

import applicationMain.FoundationsMain;
import entityClasses.*;
import guiTp3Support.PageLayout;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;

/**
 * KAN-29 read-only Viewer entry point. Lists all owners, searches public core fields and saved
 * search terms, and opens a fresh authorized detail view. Tested by
 * Tp3WindowTests.viewerAndRefinementWorkflow.
 *
 * @author Kanish Garg
 */
public final class ViewViewerHome {
  final Stage stage;
  final User user;
  final TextField search = new TextField();
  final ListView<ViewerLesson> lessons = new ListView<>();
  final Label status = new Label();
  final Button open;

  public static void displayViewerHome(Stage stage, User user) {
    display(stage, user, "");
  }

  public static void display(Stage stage, User user, String query) {
    new ViewViewerHome(stage, user, query);
  }

  private ViewViewerHome(Stage stage, User user, String query) {
    this.stage = stage;
    this.user = user;
    FoundationsMain.activeHomePage = 3;
    search.setId("viewer-search");
    search.setPromptText("Keywords in lesson text or saved search terms");
    search.setText(query);
    lessons.setId("viewer-list");
    lessons.setPrefHeight(320);
    lessons.setPlaceholder(new Label("No matching lessons. Clear the search to see all lessons."));
    ControllerViewerHome controller =
        new ControllerViewerHome(new ModelViewerHome(FoundationsMain.database), this);
    Button find = PageLayout.button("Search", "viewer-find", controller::search);
    find.getStyleClass().add("primary");
    Button clear =
        PageLayout.button(
            "Clear search",
            "viewer-clear",
            () -> {
              search.clear();
              controller.search();
              // A new scene must focus search, rather than retaining the old login-button position.
              javafx.application.Platform.runLater(search::requestFocus);
            });
    search.setOnAction(e -> controller.search());
    open = PageLayout.button("Explore lesson", "viewer-open", controller::open);
    open.getStyleClass().add("primary");
    open.setDisable(true);
    lessons
        .getSelectionModel()
        .selectedItemProperty()
        .addListener((o, a, b) -> open.setDisable(b == null));
    lessons.setOnMouseClicked(
        e -> {
          if (e.getClickCount() == 2) controller.open();
        });
    Button account =
        PageLayout.button(
            "Account update",
            "viewer-account",
            () -> guiUserUpdate.ViewUserUpdate.displayUserUpdate(stage, user));
    PageLayout.show(
        stage,
        user,
        FoundationsMain.database,
        "Viewer",
        "All lessons",
        new VBox(
            12,
            PageLayout.field("Search lessons", search),
            new FlowPane(10, 10, find, clear),
            lessons,
            new HBox(10, open, account)),
        status,
        null);
    controller.search();
    // A new scene must focus search, rather than retaining the old login-button position.
    javafx.application.Platform.runLater(search::requestFocus);
  }
}
