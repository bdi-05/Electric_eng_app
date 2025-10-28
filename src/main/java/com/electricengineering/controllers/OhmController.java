package com.electricengineering.controllers;

import com.electricengineering.App;
import com.electricengineering.Database;
import com.electricengineering.models.User;
import com.electricengineering.utils.AlertUtils;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;

public class OhmController {
    @FXML private TextField voltageField;
    @FXML private TextField currentField;
    @FXML private TextField resistanceField;
    @FXML private ComboBox<String> voltageUnit;
    @FXML private ComboBox<String> currentUnit;
    @FXML private ComboBox<String> resistanceUnit;

    private User currentUser;

    @FXML
    public void initialize() {
        currentUser = App.getCurrentUser();

        // Units
        voltageUnit.getItems().addAll("V", "mV");
        currentUnit.getItems().addAll("A", "mA");
        resistanceUnit.getItems().addAll("Ω", "kΩ", "MΩ");

        voltageUnit.setValue("V");
        currentUnit.setValue("A");
        resistanceUnit.setValue("Ω");
    }

    @FXML
    private void calculate() {
        try {
            boolean vFilled = !voltageField.getText().isEmpty();
            boolean iFilled = !currentField.getText().isEmpty();
            boolean rFilled = !resistanceField.getText().isEmpty();

            int filled = (vFilled ? 1 : 0) + (iFilled ? 1 : 0) + (rFilled ? 1 : 0);
            if (filled != 2) {
                AlertUtils.showErrorAlert("Error", "Enter exactly two values out of V, I, R");
                return;
            }

            double v = vFilled ? Double.parseDouble(voltageField.getText()) : Double.NaN;
            double i = iFilled ? Double.parseDouble(currentField.getText()) : Double.NaN;
            double r = rFilled ? Double.parseDouble(resistanceField.getText()) : Double.NaN;

            // Convert to base units
            if (!Double.isNaN(v)) v = convertToBaseVoltage(v, voltageUnit.getValue());
            if (!Double.isNaN(i)) i = convertToBaseCurrent(i, currentUnit.getValue());
            if (!Double.isNaN(r)) r = convertToBaseResistance(r, resistanceUnit.getValue());

            if (Double.isNaN(v)) {
                v = i * r;
                voltageField.setText(format(convertFromBaseVoltage(v, voltageUnit.getValue())));
            } else if (Double.isNaN(i)) {
                i = v / r;
                currentField.setText(format(convertFromBaseCurrent(i, currentUnit.getValue())));
            } else {
                r = v / i;
                resistanceField.setText(format(convertFromBaseResistance(r, resistanceUnit.getValue())));
            }
        } catch (NumberFormatException e) {
            AlertUtils.showErrorAlert("Error", "Please enter valid numbers");
        } catch (ArithmeticException e) {
            AlertUtils.showErrorAlert("Error", "Division by zero is not allowed");
        }
    }

    @FXML
    private void save() {
        try {
            double v = voltageField.getText().isEmpty() ? Double.NaN : Double.parseDouble(voltageField.getText());
            double i = currentField.getText().isEmpty() ? Double.NaN : Double.parseDouble(currentField.getText());
            double r = resistanceField.getText().isEmpty() ? Double.NaN : Double.parseDouble(resistanceField.getText());

            if (Double.isNaN(v) || Double.isNaN(i) || Double.isNaN(r)) {
                AlertUtils.showErrorAlert("Error", "Please calculate first before saving");
                return;
            }

            // Convert to base units for storage
            v = convertToBaseVoltage(v, voltageUnit.getValue());
            i = convertToBaseCurrent(i, currentUnit.getValue());
            r = convertToBaseResistance(r, resistanceUnit.getValue());

            Database db = Database.getInstance();
            db.saveOhmResult(currentUser.getId(), v, i, r);

            AlertUtils.showInfoAlert("Success", "Calculation saved successfully");
        } catch (NumberFormatException e) {
            AlertUtils.showErrorAlert("Error", "Invalid numbers");
        }
    }

    @FXML
    private void clear() {
        voltageField.clear();
        currentField.clear();
        resistanceField.clear();
    }

    @FXML
    private void back() {
        App.loadScene("main.fxml", "Electric Engineering Calculator - Main Menu");
    }

    /* --- Conversions --- */
    private double convertToBaseVoltage(double value, String unit) {
        return "mV".equals(unit) ? value / 1000.0 : value;
    }
    private double convertFromBaseVoltage(double value, String unit) {
        return "mV".equals(unit) ? value * 1000.0 : value;
    }

    private double convertToBaseCurrent(double value, String unit) {
        return "mA".equals(unit) ? value / 1000.0 : value;
    }
    private double convertFromBaseCurrent(double value, String unit) {
        return "mA".equals(unit) ? value * 1000.0 : value;
    }

    private double convertToBaseResistance(double value, String unit) {
        switch (unit) {
            case "kΩ": return value * 1_000;
            case "MΩ": return value * 1_000_000;
            default: return value;
        }
    }
    private double convertFromBaseResistance(double value, String unit) {
        switch (unit) {
            case "kΩ": return value / 1_000;
            case "MΩ": return value / 1_000_000;
            default: return value;
        }
    }

    private String format(double value) {
        return String.format("%.6f", value);
    }
}