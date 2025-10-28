package com.electricengineering.controllers;

import com.electricengineering.App;
import com.electricengineering.Database;
import com.electricengineering.utils.AlertUtils;
import javafx.fxml.FXML;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

public class RegisterController {
    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private PasswordField confirmPasswordField;

    @FXML
    private void handleRegister() {
        String username = usernameField.getText();
        String password = passwordField.getText();
        String confirmPassword = confirmPasswordField.getText();

        if (username.isEmpty() || password.isEmpty() || confirmPassword.isEmpty()) {
            AlertUtils.showErrorAlert("Error", "Please fill all fields");
            return;
        }

        if (!password.equals(confirmPassword)) {
            AlertUtils.showErrorAlert("Error", "Passwords do not match");
            return;
        }

        if (password.length() < 6) {
            AlertUtils.showErrorAlert("Error", "Password must be at least 6 characters long");
            return;
        }

        Database db = Database.getInstance();
        if (db.userExists(username)) {
            AlertUtils.showErrorAlert("Error", "Username already exists");
            return;
        }

        if (db.registerUser(username, password, "USER")) {
            AlertUtils.showInfoAlert("Success", "Registration successful. Please login.");
            App.loadScene("login.fxml", "Electric Engineering Calculator - Login");
        } else {
            AlertUtils.showErrorAlert("Error", "Registration failed");
        }
    }

    @FXML
    private void handleLoginRedirect() {
        App.loadScene("login.fxml", "Electric Engineering Calculator - Login");
    }
}