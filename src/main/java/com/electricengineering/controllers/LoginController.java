package com.electricengineering.controllers;

import com.electricengineering.App;
import com.electricengineering.Database;
import com.electricengineering.models.User;
import com.electricengineering.utils.AlertUtils;
import javafx.fxml.FXML;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

public class LoginController {
    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;

    @FXML
    private void handleLogin() {
        String username = usernameField.getText();
        String password = passwordField.getText();

        if (username.isEmpty() || password.isEmpty()) {
            AlertUtils.showErrorAlert("Error", "Please enter both username and password");
            return;
        }

        Database db = Database.getInstance();
        User user = db.authenticateUser(username, password);

        if (user != null) {
            App.setCurrentUser(user);
            App.loadScene("main.fxml", "Electric Engineering Calculator - Main Menu");
        } else {
            AlertUtils.showErrorAlert("Error", "Invalid username or password");
        }
    }

    @FXML
    private void handleRegisterRedirect() {
        App.loadScene("register.fxml", "Electric Engineering Calculator - Register");
    }
}