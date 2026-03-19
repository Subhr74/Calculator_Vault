package com.example.calculator;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {

    // ── UI ──────────────────────────────────────────────────────
    private TextView tvDisplay, tvExpression, tvPinDots;

    // ── Calculator state ─────────────────────────────────────────
    private String  currentInput  = "";
    private String  operator      = "";
    private double  firstOperand  = 0;
    private boolean freshResult   = false;   // true right after pressing =

    // ── PIN vault logic ──────────────────────────────────────────
    // Change this to your preferred 4-digit PIN
    private static final String SECRET_PIN = "8917";
    private String pinBuffer = "";            // accumulates digit keypresses

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvDisplay    = findViewById(R.id.tvDisplay);
        tvExpression = findViewById(R.id.tvExpression);
        tvPinDots    = findViewById(R.id.tvPinDots);

        setupButtons();
    }

    // ── Wire every button ────────────────────────────────────────
    private void setupButtons() {

        // Number buttons
        int[] numIds = { R.id.btn0, R.id.btn1, R.id.btn2, R.id.btn3,
                R.id.btn4, R.id.btn5, R.id.btn6, R.id.btn7,
                R.id.btn8, R.id.btn9 };

        for (int id : numIds) {
            Button btn = findViewById(id);
            btn.setOnClickListener(v -> onDigitPressed(((Button) v).getText().toString()));
        }

        // Decimal
        findViewById(R.id.btnDecimal).setOnClickListener(v -> onDecimalPressed());

        // Operators
        findViewById(R.id.btnAdd)     .setOnClickListener(v -> onOperatorPressed("+"));
        findViewById(R.id.btnSubtract).setOnClickListener(v -> onOperatorPressed("−"));
        findViewById(R.id.btnMultiply).setOnClickListener(v -> onOperatorPressed("×"));
        findViewById(R.id.btnDivide)  .setOnClickListener(v -> onOperatorPressed("÷"));

        // Actions
        findViewById(R.id.btnEquals)    .setOnClickListener(v -> onEqualsPressed());
        findViewById(R.id.btnClear)     .setOnClickListener(v -> onClearPressed());
        findViewById(R.id.btnToggleSign).setOnClickListener(v -> onToggleSign());
        findViewById(R.id.btnPercent)   .setOnClickListener(v -> onPercentPressed());
    }

    // ── Digit handler — also tracks PIN buffer ────────────────────
    private void onDigitPressed(String digit) {

        // ---- PIN tracking ----
        pinBuffer += digit;
        if (pinBuffer.length() > SECRET_PIN.length()) {
            // Keep only last N characters
            pinBuffer = pinBuffer.substring(pinBuffer.length() - SECRET_PIN.length());
        }
        updatePinDots();

        if (pinBuffer.equals(SECRET_PIN)) {
            launchVault();
            return;           // don't modify calculator display
        }
        // ---- end PIN tracking ----

        if (freshResult) {
            currentInput = "";
            freshResult  = false;
        }

        if (currentInput.equals("0")) {
            currentInput = digit;
        } else {
            currentInput += digit;
        }
        tvDisplay.setText(currentInput);
    }

    // Show subtle dots so only the user knows a PIN is being entered
    private void updatePinDots() {
        StringBuilder dots = new StringBuilder();
        for (int i = 0; i < pinBuffer.length(); i++) dots.append("• ");
        tvPinDots.setText(dots.toString().trim());
    }

    private void onDecimalPressed() {
        if (freshResult) { currentInput = "0"; freshResult = false; }
        if (!currentInput.contains(".")) {
            currentInput = currentInput.isEmpty() ? "0." : currentInput + ".";
        }
        tvDisplay.setText(currentInput);
    }

    private void onOperatorPressed(String op) {
        pinBuffer = "";          // operator press resets PIN buffer
        tvPinDots.setText("");

        if (!currentInput.isEmpty()) {
            firstOperand = Double.parseDouble(currentInput);
        }
        operator     = op;
        currentInput = "";
        freshResult  = false;
        tvExpression.setText(formatNumber(firstOperand) + " " + op);
        tvDisplay.setText("0");
    }

    private void onEqualsPressed() {
        if (operator.isEmpty() || currentInput.isEmpty()) return;

        double second = Double.parseDouble(currentInput);
        double result = 0;

        switch (operator) {
            case "+": result = firstOperand + second; break;
            case "−": result = firstOperand - second; break;
            case "×": result = firstOperand * second; break;
            case "÷":
                if (second == 0) { tvDisplay.setText("Error"); return; }
                result = firstOperand / second;
                break;
        }

        tvExpression.setText(
                formatNumber(firstOperand) + " " + operator + " " + formatNumber(second) + " =");
        tvDisplay.setText(formatNumber(result));

        currentInput = String.valueOf(result);
        operator     = "";
        freshResult  = true;
        pinBuffer    = "";
        tvPinDots.setText("");
    }

    private void onClearPressed() {
        currentInput = "";
        operator     = "";
        firstOperand = 0;
        freshResult  = false;
        pinBuffer    = "";
        tvDisplay.setText("0");
        tvExpression.setText("");
        tvPinDots.setText("");
    }

    private void onToggleSign() {
        if (currentInput.isEmpty() || currentInput.equals("0")) return;
        if (currentInput.startsWith("-")) {
            currentInput = currentInput.substring(1);
        } else {
            currentInput = "-" + currentInput;
        }
        tvDisplay.setText(currentInput);
    }

    private void onPercentPressed() {
        if (currentInput.isEmpty()) return;
        double val = Double.parseDouble(currentInput) / 100.0;
        currentInput = String.valueOf(val);
        tvDisplay.setText(formatNumber(val));
    }

    // Remove unnecessary trailing zeros: 5.0 → "5", 3.14 → "3.14"
    private String formatNumber(double d) {
        if (d == (long) d) return String.valueOf((long) d);
        return String.valueOf(d);
    }

    // ── Open the hidden vault ─────────────────────────────────────
    private void launchVault() {
        pinBuffer = "";
        tvPinDots.setText("");
        onClearPressed();                           // wipe display
        startActivity(new Intent(this, VaultActivity.class));
        overridePendingTransition(0, 0);           // no transition animation
    }
}