package tr.edu.klu.yurt.ui.login;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import tr.edu.klu.yurt.exception.AppException;
import tr.edu.klu.yurt.exception.AuthenticationException;
import tr.edu.klu.yurt.service.AuthService;
import tr.edu.klu.yurt.ui.Navigator;

/** Giriş ekranı. Doğrulama {@link AuthService}'te yapılır; bu sınıf yalnızca sonucu gösterir. */
public class LoginController {

    @FXML
    private TextField identifierField;
    @FXML
    private PasswordField passwordField;
    @FXML
    private Label errorLabel;

    private final AuthService authService = new AuthService();

    @FXML
    private void initialize() {
        Platform.runLater(identifierField::requestFocus);
    }

    @FXML
    private void onLogin() {
        hideError();
        try {
            authService.login(identifierField.getText(), passwordField.getText());
            Navigator.showMainShell();
        } catch (AuthenticationException e) {
            showError(e.getMessage());
            passwordField.clear();
            passwordField.requestFocus();
        } catch (AppException e) {
            showError(e.getMessage());
        }
    }

    private void showError(String message) {
        errorLabel.setText(message);
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
    }

    private void hideError() {
        errorLabel.setText("");
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);
    }
}
