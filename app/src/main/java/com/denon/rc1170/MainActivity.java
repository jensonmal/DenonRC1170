package com.denon.rc1170;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.ConsumerIrManager;
import android.os.Bundle;
import android.text.InputFilter;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    // Denon Sharp 15-bit IR protocol parameters
    private static final int CARRIER_HZ = 38000;
    private static final int MARK_US = 280;
    private static final int SPACE_ZERO_US = 860;
    private static final int SPACE_ONE_US = 1720;
    private static final int FRAME_GAP_US = 43560;
    private static final String SYSTEM_ADDR_5 = "01000"; // C1-C5 (LSB-first)

    private ConsumerIrManager irManager;
    private TextView statusView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        irManager = (ConsumerIrManager) getSystemService(Context.CONSUMER_IR_SERVICE);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#121316"));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(20), dp(16), dp(28));
        scroll.addView(root);

        // Header
        TextView title = new TextView(this);
        title.setText("DENON RC-1170");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        statusView = new TextView(this);
        statusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        statusView.setGravity(Gravity.CENTER);
        statusView.setPadding(0, dp(4), 0, dp(16));
        boolean hasIr = irManager != null && irManager.hasIrEmitter();
        statusView.setText(hasIr ? "IR Blaster Ready (38 kHz)" : "No IR Emitter Detected on Device");
        statusView.setTextColor(Color.parseColor(hasIr ? "#4ADE80" : "#F87171"));
        root.addView(statusView);

        // Power Section (Verified Denon Sharp Codes)
        addSectionLabel(root, "POWER");
        root.addView(makeRow(
                makeButton("PWR ON", "#166534", "100001"),
                makeButton("TOGGLE", "#B91C1C", "100000"),
                makeButton("PWR OFF", "#7F1D1D", "010001")
        ));

        // Master Volume & Mute
        addSectionLabel(root, "VOLUME");
        root.addView(makeRow(
                makeButton("VOL -", "#1E3A8A", "010011"),
                makeButton("MUTE", "#92400E", "000011"),
                makeButton("VOL +", "#1E3A8A", "100011")
        ));

        // Input Sources
        addSectionLabel(root, "INPUT SELECT");
        root.addView(makeRow(
                makeButton("CBL/SAT", "#27272A", "000100"),
                makeButton("DVD", "#27272A", "110001"),
                makeButton("BLU-RAY", "#27272A", "010100")
        ));
        root.addView(makeRow(
                makeButton("GAME", "#27272A", "101100"),
                makeButton("TV", "#27272A", "100100"),
                makeButton("TUNER", "#27272A", "101000")
        ));
        root.addView(makeRow(
                makeButton("CD", "#27272A", "001000"),
                makeButton("PHONO", "#27272A", "110000")
        ));

        // Audio & Navigation
        addSectionLabel(root, "CONTROL & SURROUND");
        root.addView(makeRow(
                makeButton("STANDARD", "#3F3F46", "001001"),
                makeButton("ENTER", "#0F766E", "000001"),
                makeButton("RIGHT >", "#3F3F46", "101110")
        ));

        // Channel Levels
        addSectionLabel(root, "CHANNEL LEVELS");
        root.addView(makeRow(
                makeButton("FL -", "#27272A", "111000"),
                makeButton("FL +", "#27272A", "010000"),
                makeButton("FR -", "#27272A", "000010"),
                makeButton("FR +", "#27272A", "110100")
        ));
        root.addView(makeRow(
                makeButton("SL -", "#27272A", "001011"),
                makeButton("SL +", "#27272A", "110011"),
                makeButton("SR -", "#27272A", "111010"),
                makeButton("SR +", "#27272A", "011010")
        ));

        // Raw 6-bit Denon Sharp Code Tester (C6-C11 LSB-first)
        addSectionLabel(root, "TEST EXTRA 6-BIT CODE (C6-C11)");
        LinearLayout testRow = new LinearLayout(this);
        testRow.setOrientation(LinearLayout.HORIZONTAL);
        testRow.setPadding(0, dp(4), 0, dp(4));

        final EditText input = new EditText(this);
        input.setHint("e.g. 000011 (MUTE)");
        input.setTextColor(Color.WHITE);
        input.setHintTextColor(Color.parseColor("#71717A"));
        input.setBackground(makeRoundedBg("#1F2026", 10));
        input.setPadding(dp(12), dp(12), dp(12), dp(12));
        input.setSingleLine(true);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(6)});
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 2f);
        inputParams.setMargins(dp(4), dp(4), dp(4), dp(4));
        input.setLayoutParams(inputParams);

        Button testBtn = new Button(this);
        testBtn.setText("SEND");
        testBtn.setTextColor(Color.WHITE);
        testBtn.setBackground(makeRoundedBg("#4F46E5", 10));
        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                0, dp(48), 1f);
        btnParams.setMargins(dp(4), dp(4), dp(4), dp(4));
        testBtn.setLayoutParams(btnParams);
        testBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                String code = input.getText().toString().trim();
                if (!code.matches("[01]{6}")) {
                    Toast.makeText(MainActivity.this,
                            "Enter exactly 6 binary digits (0 or 1)",
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                sendDenonSharpCommand(code, "TEST " + code);
            }
        });

        testRow.addView(input);
        testRow.addView(testBtn);
        root.addView(testRow);

        setContentView(scroll);
    }

    private void sendDenonSharpCommand(String data6Bits, String label) {
        if (irManager == null || !irManager.hasIrEmitter()) {
            statusView.setText("Cannot transmit: no IR emitter found");
            statusView.setTextColor(Color.parseColor("#F87171"));
            return;
        }
        try {
            int[] pattern = buildDenonSharpPattern(data6Bits);
            irManager.transmit(CARRIER_HZ, pattern);
            statusView.setText("Sent: " + label + " (" + data6Bits + ")");
            statusView.setTextColor(Color.parseColor("#60A5FA"));
        } catch (Exception e) {
            statusView.setText("TX Error: " + e.getMessage());
            statusView.setTextColor(Color.parseColor("#F87171"));
        }
    }

    // Builds 3-frame Denon Sharp sequence: normal + inverted + normal (96 ints)
    private int[] buildDenonSharpPattern(String data6Bits) {
        String normalFrame = SYSTEM_ADDR_5 + data6Bits + "1100";            // 15 bits
        String invertedFrame = SYSTEM_ADDR_5 + invertBits(data6Bits) + "0011"; // 15 bits
        String[] frames = new String[]{normalFrame, invertedFrame, normalFrame};

        int[] pattern = new int[frames.length * (15 * 2 + 2)];
        int idx = 0;
        for (String frame : frames) {
            for (int i = 0; i < 15; i++) {
                pattern[idx++] = MARK_US;
                pattern[idx++] = (frame.charAt(i) == '1') ? SPACE_ONE_US : SPACE_ZERO_US;
            }
            pattern[idx++] = MARK_US;
            pattern[idx++] = FRAME_GAP_US;
        }
        return pattern;
    }

    private String invertBits(String bits) {
        StringBuilder sb = new StringBuilder(bits.length());
        for (int i = 0; i < bits.length(); i++) {
            sb.append(bits.charAt(i) == '0' ? '1' : '0');
        }
        return sb.toString();
    }

    private void addSectionLabel(LinearLayout parent, String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.parseColor("#9CA3AF"));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(dp(4), dp(14), dp(4), dp(4));
        parent.addView(tv);
    }

    private LinearLayout makeRow(Button... buttons) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (Button b : buttons) {
            row.addView(b);
        }
        return row;
    }

    private Button makeButton(final String label, String hexColor, final String data6Bits) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(Color.WHITE);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        b.setAllCaps(true);
        b.setBackground(makeRoundedBg(hexColor, 12));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(56), 1f);
        params.setMargins(dp(4), dp(4), dp(4), dp(4));
        b.setLayoutParams(params);
        b.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                sendDenonSharpCommand(data6Bits, label);
            }
        });
        return b;
    }

    private GradientDrawable makeRoundedBg(String hexColor, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.parseColor(hexColor));
        gd.setCornerRadius(dp(radiusDp));
        return gd;
    }

    private int dp(int value) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics());
    }
}
