package com.electricengineering.controllers;

import com.electricengineering.App;
import com.electricengineering.Database;
import com.electricengineering.models.User;
import com.electricengineering.utils.AlertUtils;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Line;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Text;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class DividerController {
    @FXML private TextField vinField;
    @FXML private TextField voutField;
    @FXML private TextField toleranceField;
    @FXML private ComboBox<String> resistorSeries;
    @FXML private TextField minResistanceField;
    @FXML private TextField maxResistanceField;
    @FXML private Pane circuitPane;

    private User currentUser;

    @FXML
    public void initialize() {
        currentUser = App.getCurrentUser();

        resistorSeries.getItems().addAll("E6", "E12", "E24", "E96");
        resistorSeries.setValue("E24");

        toleranceField.setText("1");        // %
        minResistanceField.setText("100");  // Ω
        maxResistanceField.setText("1000000");
    }

    /* ===================== UI actions ===================== */

    @FXML
    private void calculate() {
        try {
            double vin          = Double.parseDouble(vinField.getText());
            double voutRequired = Double.parseDouble(voutField.getText());
            double tolerance    = Double.parseDouble(toleranceField.getText());
            String series       = resistorSeries.getValue();
            double rMin         = Double.parseDouble(minResistanceField.getText());
            double rMax         = Double.parseDouble(maxResistanceField.getText());

            if (vin <= 0 || voutRequired <= 0 || voutRequired >= vin) {
                AlertUtils.showErrorAlert("Error", "Vout must be > 0 and < Vin");
                return;
            }
            if (tolerance <= 0 || tolerance > 100) {
                AlertUtils.showErrorAlert("Error", "Tolerance must be in (0..100]");
                return;
            }
            if (rMin <= 0 || rMax <= 0 || rMin >= rMax) {
                AlertUtils.showErrorAlert("Error", "Rmin must be < Rmax and both > 0");
                return;
            }

            List<Double> values = generateResistorValues(series, rMin, rMax);
            if (values.isEmpty()) {
                AlertUtils.showInfoAlert("Result", "No standard values in range");
                return;
            }

            List<Solution> solutions = findSolutions(vin, voutRequired, tolerance, values);

            if (solutions.isEmpty()) {
                circuitPane.getChildren().clear();
                AlertUtils.showInfoAlert("Result", "No suitable resistor combinations found");
                return;
            }

            Solution best = solutions.get(0);
            drawCircuit(best);

            Database db = Database.getInstance();
            db.saveDividerResult(
                    currentUser.getId(), vin, voutRequired, tolerance, series,
                    rMin, rMax, best.resistorCount, best.configuration,
                    best.resistors.toString(), best.vout, best.errorPct
            );

            AlertUtils.showInfoAlert("Success",
                    String.format("Best: %s, Vout=%.4f V, error=%.3f%%, I=%.6f A",
                            best.configuration, best.vout, best.errorPct, best.currentA));

        } catch (NumberFormatException e) {
            AlertUtils.showErrorAlert("Error", "Please enter valid numbers");
        }
    }

    @FXML
    private void clear() {
        vinField.clear();
        voutField.clear();
        toleranceField.clear();
        minResistanceField.clear();
        maxResistanceField.clear();
        circuitPane.getChildren().clear();
    }

    @FXML
    private void back() {
        App.loadScene("main.fxml", "Electric Engineering Calculator - Main Menu");
    }

    /* ===================== Core logic ===================== */

    /** Generate E-series values within [min..max] as base×10^k. */
    private List<Double> generateResistorValues(String series, double min, double max) {
        double[] base;
        switch (series) {
            case "E6"  -> base = new double[]{1.0, 1.5, 2.2, 3.3, 4.7, 6.8};
            case "E12" -> base = new double[]{1.0, 1.2, 1.5, 1.8, 2.2, 2.7, 3.3, 3.9, 4.7, 5.6, 6.8, 8.2};
            case "E24" -> base = new double[]{1.0, 1.1, 1.2, 1.3, 1.5, 1.6, 1.8, 2.0, 2.2, 2.4, 2.7, 3.0,
                    3.3, 3.6, 3.9, 4.3, 4.7, 5.1, 5.6, 6.2, 6.8, 7.5, 8.2, 9.1};
            case "E96" -> base = new double[]{ // укороченный список E96 (достаточно для задания)
                    1.00,1.02,1.05,1.07,1.10,1.13,1.15,1.18,1.21,1.24,1.27,1.30,1.33,1.37,1.40,1.43,
                    1.47,1.50,1.54,1.58,1.62,1.65,1.69,1.74,1.78,1.82,1.87,1.91,1.96,2.00,2.05,2.10,
                    2.15,2.21,2.26,2.32,2.37,2.43,2.49,2.55,2.61,2.67,2.74,2.80,2.87,2.94,3.01,3.09,
                    3.16,3.24,3.32,3.40,3.48,3.57,3.65,3.74,3.83,3.92,4.02,4.12,4.22,4.32,4.42,4.53,
                    4.64,4.75,4.87,4.99,5.11,5.23,5.36,5.49,5.62,5.76,5.90,6.04,6.19,6.34,6.49,6.65,
                    6.81,6.98,7.15,7.32,7.50,7.68,7.87,8.06,8.25,8.45,8.66,8.87,9.09,9.31,9.53,9.76};
            default    -> base = new double[]{1.0, 1.5, 2.2, 3.3, 4.7, 6.8};
        }

        List<Double> out = new ArrayList<>();
        // степени десятки от 10^floor(log10(min)) до 10^ceil(log10(max))
        int kMin = (int)Math.floor(Math.log10(min));
        int kMax = (int)Math.ceil(Math.log10(max));
        for (int k = kMin-1; k <= kMax+1; k++) {
            double mul = Math.pow(10, k);
            for (double b : base) {
                double v = b * mul;
                if (v >= min && v <= max) out.add(v);
            }
        }
        // маленькая сортировка на всякий случай
        out.sort(Double::compare);
        return out;
    }

    /** Собираем решения: 2R и 3R (Rtop=R1, Rbot=(R2||R3)). */
    private List<Solution> findSolutions(double vin, double voutReq, double tolPct, List<Double> rs) {
        List<Solution> sols = new ArrayList<>();
        double reqRatio = voutReq / vin;

        // 2 резистора
        for (double r1 : rs) {
            for (double r2 : rs) {
                double ratio = r2 / (r1 + r2);
                double vout = ratio * vin;
                double err  = Math.abs(vout - voutReq) / voutReq * 100.0;
                if (err <= tolPct) {
                    double i = vin / (r1 + r2);
                    sols.add(new Solution(2, "2R: Rtop=R1, Rbot=R2", List.of(r1, r2), vout, err, i));
                }
            }
        }

        // 3 резистора: Rtop=R1, Rbot=(R2 || R3)
        for (double r1 : rs) {
            for (double r2 : rs) {
                for (double r3 : rs) {
                    double rbot = parallel(r2, r3);
                    double ratio = rbot / (r1 + rbot);
                    double vout = ratio * vin;
                    double err  = Math.abs(vout - voutReq) / voutReq * 100.0;
                    if (err <= tolPct) {
                        double i = vin / (r1 + rbot);
                        sols.add(new Solution(3, "3R: Rtop=R1, Rbot=(R2||R3)", List.of(r1, r2, r3), vout, err, i));
                    }
                }
            }
        }

        // сортировка: error → resistorCount → current
        sols.sort(Comparator
                .comparingDouble((Solution s) -> s.errorPct)
                .thenComparingInt(s -> s.resistorCount)
                .thenComparingDouble(s -> s.currentA));
        return sols;
    }

    private double parallel(double a, double b) {
        return (a*b)/(a+b);
    }

    /* ===================== Drawing ===================== */

    private void drawCircuit(Solution s) {
        circuitPane.getChildren().clear();

        double w = circuitPane.getWidth();
        double h = circuitPane.getHeight();
        double cx = w / 2.0;
        double cy = h / 2.0;

        // labels
        Text title = new Text(20, 20, String.format("%s | Vout=%.4f V | error=%.3f%% | I=%.6f A",
                s.configuration, s.vout, s.errorPct, s.currentA));
        title.setFill(Color.DARKBLUE);
        circuitPane.getChildren().add(title);

        Text vinT  = new Text(cx - 140, cy - 90, "Vin");
        Text voutT = new Text(cx + 100, cy, "Vout");
        Text gndT  = new Text(cx - 140, cy + 100, "GND");
        circuitPane.getChildren().addAll(vinT, voutT, gndT);

        if (s.resistorCount == 2) {
            drawTwoResistorCircuit(cx, cy, s.resistors);
        } else {
            drawThreeResistorCircuit(cx, cy, s.resistors);
        }
    }

    private void drawTwoResistorCircuit(double cx, double cy, List<Double> r) {
        // вертикальная «стойка» из двух резисторов
        Rectangle r1 = new Rectangle(cx - 10, cy - 70, 20, 60);
        Rectangle r2 = new Rectangle(cx - 10, cy + 10, 20, 60);
        Text t1 = new Text(cx - 60, cy - 75, fmtOhm(r.get(0)));
        Text t2 = new Text(cx - 60, cy + 85, fmtOhm(r.get(1)));

        Line vinL   = new Line(cx - 120, cy - 70, cx - 10, cy - 70);
        Line voutL  = new Line(cx + 10, cy, cx + 120, cy);
        Line gndTop = new Line(cx - 120, cy + 70, cx - 10, cy + 70);
        Line jumper = new Line(cx + 10, cy - 10, cx + 10, cy + 10);

        circuitPane.getChildren().addAll(r1, r2, t1, t2, vinL, voutL, gndTop, jumper);
    }

    private void drawThreeResistorCircuit(double cx, double cy, List<Double> r) {
        // R1 сверху, R2 || R3 снизу
        Rectangle rt = new Rectangle(cx - 10, cy - 70, 20, 60);
        Text tt = new Text(cx - 60, cy - 75, fmtOhm(r.get(0)));

        Rectangle rb1 = new Rectangle(cx - 40, cy + 10, 20, 60);
        Rectangle rb2 = new Rectangle(cx + 20, cy + 10, 20, 60);
        Text tb1 = new Text(cx - 80, cy + 85, fmtOhm(r.get(1)));
        Text tb2 = new Text(cx -  0, cy + 85, fmtOhm(r.get(2)));

        Line vinL  = new Line(cx - 120, cy - 70, cx - 10, cy - 70);
        Line joinT = new Line(cx + 10,  cy - 10, cx + 10, cy + 10);
        Line busL  = new Line(cx - 20,  cy + 10, cx + 40,  cy + 10);   // верхняя шина параллели
        Line busG  = new Line(cx - 20,  cy + 70, cx + 40,  cy + 70);   // нижняя шина параллели
        Line voutL = new Line(cx + 10,  cy,      cx + 120, cy);
        Line gndL  = new Line(cx - 120, cy + 70, cx - 20,  cy + 70);

        circuitPane.getChildren().addAll(rt, rb1, rb2, tt, tb1, tb2,
                vinL, joinT, busL, busG, voutL, gndL);
    }

    private String fmtOhm(double r) {
        if (r >= 1_000_000) return String.format("%.3f MΩ", r / 1_000_000.0);
        if (r >= 1_000)     return String.format("%.3f kΩ", r / 1_000.0);
        return String.format("%.0f Ω", r);
    }

    /* ===================== Model ===================== */

    private static class Solution {
        int resistorCount;
        String configuration;
        List<Double> resistors; // порядок: [R1, R2] или [R1, R2, R3]
        double vout;
        double errorPct;
        double currentA;

        Solution(int count, String config, List<Double> rs, double vout, double err, double i) {
            this.resistorCount = count;
            this.configuration = config;
            this.resistors = rs;
            this.vout = vout;
            this.errorPct = err;
            this.currentA = i;
        }
    }
}