/* Copyright (c) 2027 comtel2000 (BSD 3-Clause) */
package org.comtel2000.samples.fx;

import static org.comtel2000.keyboard.core.VkProperties.VK_LOCALE;
import static org.comtel2000.keyboard.core.VkProperties.VK_STATE;
import static org.comtel2000.keyboard.core.VkProperties.VK_STATE_DISABLED;
import static org.comtel2000.keyboard.core.VkProperties.VK_TYPE;
import static org.comtel2000.keyboard.core.VkProperties.VK_TYPE_EMAIL;
import static org.comtel2000.keyboard.core.VkProperties.VK_TYPE_NUMERIC;
import static org.comtel2000.keyboard.core.VkProperties.VK_TYPE_URL;

import java.util.Locale;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.ToolBar;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import org.comtel2000.keyboard.control.DockedKeyboard;
import org.comtel2000.keyboard.control.KeyBoardBuilder;
import org.comtel2000.keyboard.control.KeyboardPane;
import org.comtel2000.keyboard.core.KeyboardTheme;

/** JavaFX demo showcasing the in-window {@link DockedKeyboard} integration. */
public class DockedDemo extends Application {

  public static void main(String[] args) {
    Application.launch(args);
  }

  @Override
  public void start(Stage stage) {
    stage.setTitle(
        "FX Docked Keyboard Demo (" + System.getProperty("javafx.runtime.version") + ")");

    VBox pane = new VBox(12);
    pane.setPadding(new Insets(16));

    Button popupButton = new Button("Popup");
    popupButton.setOnAction(act -> {
      TextInputDialog dialog = new TextInputDialog("Popup");
      dialog.initOwner(stage);
      dialog.setTitle("Text Input Dialog");
      dialog.setContentText("Please enter your name:");
      dialog.showAndWait();
    });

    CheckBox popupFallback = new CheckBox("Popup Fallback");
    popupFallback.setSelected(true);

    ComboBox<KeyboardTheme> themeSelector = new ComboBox<>();
    themeSelector.getItems().setAll(KeyboardTheme.values());
    themeSelector.setValue(KeyboardTheme.DARK);

    pane.getChildren()
        .add(new ToolBar(popupButton, popupFallback, new Label("Theme:"), themeSelector));

    pane.getChildren().add(new Label("Text"));
    TextField tf0 = new TextField();
    tf0.setPromptText("text");
    pane.getChildren().add(tf0);

    pane.getChildren().add(new Label("Numeric"));
    TextField tf1 = new TextField();
    tf1.setPromptText("0-9");
    tf1.getProperties().put(VK_TYPE, VK_TYPE_NUMERIC);
    pane.getChildren().add(tf1);

    pane.getChildren().add(new Label("Locale 'de'"));
    TextField tf2 = new TextField();
    tf2.setPromptText("switch locale to 'DE'");
    tf2.getProperties().put(VK_LOCALE, "de");
    pane.getChildren().add(tf2);

    pane.getChildren().add(new Label("Email / URL"));
    TextField tf3 = new TextField();
    tf3.setPromptText("email");
    tf3.getProperties().put(VK_TYPE, VK_TYPE_EMAIL);
    pane.getChildren().add(tf3);

    TextField tf4 = new TextField();
    tf4.setPromptText("url");
    tf4.getProperties().put(VK_TYPE, VK_TYPE_URL);
    pane.getChildren().add(tf4);

    TextField tf5 = new TextField();
    tf5.setPromptText("no keyboard");
    tf5.getProperties().put(VK_STATE, VK_STATE_DISABLED);
    pane.getChildren().add(tf5);

    ComboBox<String> combo = new ComboBox<>();
    combo.getItems().addAll("100", "200", "300");
    combo.setEditable(true);
    combo.getProperties().put(VK_TYPE, VK_TYPE_NUMERIC);
    pane.getChildren().add(combo);

    pane.getChildren().add(new TextArea());
    pane.getChildren().add(new PasswordField());

    Scene scene = new Scene(pane, 920, 560);
    var builder = KeyBoardBuilder.create();
    builder.initLocale(Locale.ENGLISH);
    builder.layer(org.comtel2000.keyboard.core.DefaultLayer.NUMBLOCK);
    KeyboardPane keyboardPane = builder.build();
    themeSelector.valueProperty().bindBidirectional(keyboardPane.themeProperty());
    DockedKeyboard docked = DockedKeyboard.attach(scene, keyboardPane);
    docked.popupFallbackProperty().bindBidirectional(popupFallback.selectedProperty());

    stage.setScene(scene);
    stage.show();
  }
}
