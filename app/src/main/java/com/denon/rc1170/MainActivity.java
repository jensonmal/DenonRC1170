package com.denon.rc1170;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.hardware.ConsumerIrManager;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class MainActivity extends Activity {

    // Denon Sharp 15-bit IR timing (verified working on Honor 600 + AVR-1513)
    private static final int SHARP_CARRIER_HZ = 38000;
    private static final int S_MARK_US = 280;
    private static final int S_SPACE_ZERO_US = 860;
    private static final int S_SPACE_ONE_US = 1720;
    private static final int S_FRAME_GAP_US = 43560;

    // Denon Kaseikyo 48-bit IR timing (T = 432 us, 37 kHz, Remote ID 1)
    private static final int KASEIKYO_CARRIER_HZ = 37000;
    private static final int K_HEADER_MARK_US = 3456;   // 8T
    private static final int K_HEADER_SPACE_US = 1728;  // 4T
    private static final int K_BIT_MARK_US = 432;       // 1T
    private static final int K_SPACE_ZERO_US = 432;     // 1T
    private static final int K_SPACE_ONE_US = 1296;     // 3T
    private static final int K_FRAME_GAP_US = 74736;    // 173T
    private static final int K_GENRE1_MAIN = 4;         // 0010 LSB-first
    private static final int K_GENRE2_MAIN = 1;         // 1000 LSB-first (ID 1)
    private static final int K_REMOTE_ID_1 = 0;         // bits 39-40 = 00

    // RC-1170 color palette
    private static final String BG_SCREEN = "#0E1013";
    private static final String BG_BODY = "#1C1E22";
    private static final String BORDER_BODY = "#2D3138";
    private static final String BTN_POWER = "#D32F2F";
    private static final String BTN_POWER_PRESS = "#B71C1C";
    private static final String BTN_LIGHT = "#C3D8E0";
    private static final String BTN_LIGHT_PRESS = "#95B3BF";
    private static final String BTN_LIGHT_BORDER = "#89A3AE";
    private static final String BTN_DARK = "#2B2E33";
    private static final String BTN_DARK_PRESS = "#434850";
    private static final String BTN_DARK_BORDER = "#40444C";
    private static final String TEXT_LIGHT = "#E8ECEF";
    private static final String TEXT_DARK = "#111827";
    private static final String TEXT_DIM = "#9CA3AF";

    private static class IrCmd {
        final String addr5;
        final String ext2;
        final String data6;
        final int kData; // -1 if Sharp-only
        final String label;
        final String refSharp;
        final String refKaseikyo;

        private IrCmd(String addr5, String ext2, String data6, int kData,
                      String label, String refSharp, String refKaseikyo) {
            this.addr5 = addr5;
            this.ext2 = ext2;
            this.data6 = data6;
            this.kData = kData;
            this.label = label;
            this.refSharp = refSharp;
            this.refKaseikyo = refKaseikyo;
        }

        static IrCmd sharpOnly(String addr5, String ext2, String data6, String label, String ref) {
            return new IrCmd(addr5, ext2, data6, -1, label, ref, null);
        }

        static IrCmd kaseikyoOnly(int kData, String label, String ref) {
            return new IrCmd(null, null, null, kData, label, null, ref);
        }

        static IrCmd dual(String addr5, String ext2, String data6, String refS,
                          int kData, String refK, String label) {
            return new IrCmd(addr5, ext2, data6, kData, label, refS, refK);
        }

        boolean hasSharp() {
            return addr5 != null;
        }

        boolean hasKaseikyo() {
            return kData >= 0;
        }
    }

    // Verified AVR-1513 Remote Code List (Ver. 01) commands
    private static final IrCmd CMD_POWER = IrCmd.dual("01000", "11", "100000", "RCSHP0230001", 5, "RCKSK0410005", "POWER");
    private static final IrCmd CMD_PWR_ON = IrCmd.sharpOnly("01000", "11", "100001", "POWER ON", "RCSHP0230033");
    private static final IrCmd CMD_PWR_OFF = IrCmd.sharpOnly("01000", "11", "010001", "POWER OFF", "RCSHP0230034");

    private static final IrCmd CMD_QS1 = IrCmd.kaseikyoOnly(292, "QUICK SELECT 1", "RCKSK0410292");
    private static final IrCmd CMD_QS2 = IrCmd.kaseikyoOnly(293, "QUICK SELECT 2", "RCKSK0410293");
    private static final IrCmd CMD_QS3 = IrCmd.kaseikyoOnly(294, "QUICK SELECT 3", "RCKSK0410294");
    private static final IrCmd CMD_QS4 = IrCmd.kaseikyoOnly(295, "QUICK SELECT 4", "RCKSK0410295");

    private static final IrCmd CMD_CBL_SAT = IrCmd.sharpOnly("01000", "11", "000100", "CBL/SAT", "RCSHP0230008");
    private static final IrCmd CMD_DVD = IrCmd.sharpOnly("01000", "11", "110001", "DVD", "RCSHP0230035");
    private static final IrCmd CMD_BLURAY = IrCmd.sharpOnly("01000", "11", "010100", "Blu-ray", "RCSHP0230010");
    private static final IrCmd CMD_GAME = IrCmd.sharpOnly("01000", "11", "101100", "GAME", "RCSHP0230013");
    private static final IrCmd CMD_AUX = IrCmd.sharpOnly("01000", "11", "001100", "AUX", "RCSHP0230012");
    private static final IrCmd CMD_TV_AUDIO = IrCmd.sharpOnly("01000", "11", "100100", "TV AUDIO", "RCSHP0230009");
    private static final IrCmd CMD_TUNER = IrCmd.sharpOnly("01000", "11", "101000", "TUNER", "RCSHP0230005");

    private static final IrCmd CMD_MEMORY = IrCmd.dual("00110", "11", "001100", "RCSHP0C30012", 160, "RCKSK0410160", "MEMORY");
    private static final IrCmd CMD_BAND = IrCmd.dual("00110", "11", "111010", "RCSHP0C30023", 152, "RCKSK0410152", "BAND");
    private static final IrCmd CMD_SHIFT = IrCmd.dual("00110", "11", "101100", "RCSHP0C30013", 148, "RCKSK0410148", "SHIFT");
    private static final IrCmd CMD_MODE = IrCmd.dual("00110", "11", "000110", "RCSHP0C30024", 156, "RCKSK0410156", "MODE");
    private static final IrCmd CMD_CH_UP = IrCmd.dual("00110", "11", "011010", "RCSHP0C30022", 146, "RCKSK0410146", "CHANNEL +");
    private static final IrCmd CMD_CH_DN = IrCmd.dual("00110", "11", "101010", "RCSHP0C30021", 147, "RCKSK0410147", "CHANNEL -");
    private static final IrCmd CMD_TUNE_UP = IrCmd.dual("00110", "11", "100110", "RCSHP0C30025", 144, "RCKSK0410144", "TUNE +");
    private static final IrCmd CMD_TUNE_DN = IrCmd.dual("00110", "11", "010110", "RCSHP0C30026", 145, "RCKSK0410145", "TUNE -");

    private static final IrCmd CMD_CH_LEVEL = IrCmd.dual("00110", "01", "111101", "RCSHP0C20047", 378, "RCKSK0410378", "CH LEVEL");
    private static final IrCmd CMD_SLEEP = IrCmd.kaseikyoOnly(836, "SLEEP", "RCKSK0410836");
    private static final IrCmd CMD_DIMMER = IrCmd.dual("00110", "11", "111110", "RCSHP0C30031", 656, "RCKSK0410656", "DIMMER");
    private static final IrCmd CMD_SEARCH = IrCmd.dual("00110", "11", "010010", "RCSHP0C30018", 163, "RCKSK0410163", "SEARCH");

    private static final IrCmd CMD_INFO = IrCmd.dual("01000", "11", "111110", "RCSHP0230031", 624, "RCKSK0410624", "INFO");
    private static final IrCmd CMD_AUDIO = IrCmd.dual("00110", "01", "100001", "RCSHP0C20033", 448, "RCKSK0410448", "AUDIO (SURR PARAM)");
    private static final IrCmd CMD_UP = IrCmd.dual("00110", "01", "110001", "RCSHP0C20035", 27, "RCKSK0410027", "CURSOR UP");
    private static final IrCmd CMD_DOWN = IrCmd.dual("00110", "01", "001001", "RCSHP0C20036", 28, "RCKSK0410028", "CURSOR DOWN");
    private static final IrCmd CMD_LEFT = IrCmd.dual("00110", "10", "111111", "RCSHP0C10063", 29, "RCKSK0410029", "CURSOR LEFT");
    private static final IrCmd CMD_RIGHT = IrCmd.dual("01000", "11", "101110", "RCSHP0230029", 30, "RCKSK0410030", "CURSOR RIGHT");
    private static final IrCmd CMD_ENTER = IrCmd.dual("01000", "11", "000001", "RCSHP0230032", 31, "RCKSK0410031", "ENTER");
    private static final IrCmd CMD_BACK = IrCmd.kaseikyoOnly(34, "BACK", "RCKSK0410034");
    private static final IrCmd CMD_SETUP = IrCmd.dual("00110", "01", "000001", "RCSHP0C20032", 35, "RCKSK0410035", "SETUP");

    private static final IrCmd CMD_VOL_UP = IrCmd.dual("01000", "11", "100011", "RCSHP0230049", 368, "RCKSK0410368", "VOLUME UP");
    private static final IrCmd CMD_VOL_DN = IrCmd.dual("01000", "11", "010011", "RCSHP0230050", 369, "RCKSK0410369", "VOLUME DOWN");

    private static final IrCmd CMD_NIGHT = IrCmd.dual("00100", "01", "000110", "RCSHP0420024", 546, "RCKSK0410546", "NIGHT");
    private static final IrCmd CMD_RESTORER = IrCmd.kaseikyoOnly(548, "RESTORER", "RCKSK0410548");
    private static final IrCmd CMD_TONE = IrCmd.kaseikyoOnly(406, "TONE", "RCKSK0410406");
    private static final IrCmd CMD_MUTE = IrCmd.dual("01000", "11", "000011", "RCSHP0230048", 370, "RCKSK0410370", "MUTE");

    private static final IrCmd CMD_SURR_PREV = IrCmd.kaseikyoOnly(332, "SURROUND PREV", "RCKSK0410332");
    private static final IrCmd CMD_SURR_NEXT = IrCmd.kaseikyoOnly(336, "SURROUND NEXT", "RCKSK0410336");
    private static final IrCmd CMD_DELAY_DN = IrCmd.kaseikyoOnly(622, "AUDIO DELAY -", "RCKSK0410622");
    private static final IrCmd CMD_DELAY_UP = IrCmd.kaseikyoOnly(621, "AUDIO DELAY +", "RCKSK0410621");

    // Extra AVR-1513 codes inside expandable panel below remote
    private static final IrCmd CMD_OPTION = IrCmd.kaseikyoOnly(949, "OPTION", "RCKSK0410949");
    private static final IrCmd CMD_STANDARD = IrCmd.sharpOnly("01000", "11", "001001", "STANDARD", "RCSHP0230036");
    private static final IrCmd CMD_STEREO = IrCmd.sharpOnly("00110", "01", "101110", "STEREO", "RCSHP0C20029");
    private static final IrCmd CMD_DIRECT = IrCmd.sharpOnly("00110", "01", "011110", "DIRECT", "RCSHP0C20030");
    private static final IrCmd CMD_MCH_ST = IrCmd.sharpOnly("00110", "01", "000101", "MULTI CH ST", "RCSHP0C20040");
    private static final IrCmd CMD_TEST_TONE = IrCmd.sharpOnly("01000", "11", "010101", "TEST TONE", "RCSHP0230042");
    private static final IrCmd CMD_INPUT_MODE = IrCmd.sharpOnly("00110", "01", "011011", "INPUT MODE", "RCSHP0C20054");
    private static final IrCmd CMD_STATUS = IrCmd.sharpOnly("01000", "11", "011110", "STATUS", "RCSHP0230030");
    private static final IrCmd CMD_DELAY_MODE = IrCmd.kaseikyoOnly(620, "DELAY MODE", "RCKSK0410620");
    private static final IrCmd CMD_DYN_EQ = IrCmd.kaseikyoOnly(547, "DYNAMIC EQ", "RCKSK0410547");
    private static final IrCmd CMD_DYN_VOL = IrCmd.kaseikyoOnly(545, "DYNAMIC VOL", "RCKSK0410545");
    private static final IrCmd CMD_TONE_ON = IrCmd.sharpOnly("01000", "11", "010111", "TONE ON", "RCSHP0230058");
    private static final IrCmd CMD_TONE_OFF = IrCmd.sharpOnly("01000", "11", "100111", "TONE OFF", "RCSHP0230057");

    // Direct speaker trims via Kaseikyo 48-bit (RCKSK0410384..0395)
    private static final IrCmd CMD_K_FL_UP = IrCmd.kaseikyoOnly(384, "FL + (K48)", "RCKSK0410384");
    private static final IrCmd CMD_K_FL_DN = IrCmd.kaseikyoOnly(385, "FL - (K48)", "RCKSK0410385");
    private static final IrCmd CMD_K_FR_UP = IrCmd.kaseikyoOnly(386, "FR + (K48)", "RCKSK0410386");
    private static final IrCmd CMD_K_FR_DN = IrCmd.kaseikyoOnly(387, "FR - (K48)", "RCKSK0410387");
    private static final IrCmd CMD_K_C_UP = IrCmd.kaseikyoOnly(388, "C + (K48)", "RCKSK0410388");
    private static final IrCmd CMD_K_C_DN = IrCmd.kaseikyoOnly(389, "C - (K48)", "RCKSK0410389");
    private static final IrCmd CMD_K_SW_UP = IrCmd.kaseikyoOnly(390, "SW + (K48)", "RCKSK0410390");
    private static final IrCmd CMD_K_SW_DN = IrCmd.kaseikyoOnly(391, "SW - (K48)", "RCKSK0410391");
    private static final IrCmd CMD_K_SL_UP = IrCmd.kaseikyoOnly(392, "SL + (K48)", "RCKSK0410392");
    private static final IrCmd CMD_K_SL_DN = IrCmd.kaseikyoOnly(393, "SL - (K48)", "RCKSK0410393");
    private static final IrCmd CMD_K_SR_UP = IrCmd.kaseikyoOnly(394, "SR + (K48)", "RCKSK0410394");
    private static final IrCmd CMD_K_SR_DN = IrCmd.kaseikyoOnly(395, "SR - (K48)", "RCKSK0410395");

    private ConsumerIrManager irManager;
    private TextView statusView;
    private boolean preferKaseikyoForDual = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        irManager = (ConsumerIrManager) getSystemService(Context.CONSUMER_IR_SERVICE);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor(BG_SCREEN));

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setGravity(Gravity.CENTER_HORIZONTAL);
        outer.setPadding(dp(12), dp(12), dp(12), dp(24));
        scroll.addView(outer);

        // Status pill above remote
        statusView = new TextView(this);
        statusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        statusView.setGravity(Gravity.CENTER);
        statusView.setPadding(dp(10), dp(4), dp(10), dp(8));
        boolean hasIr = irManager != null && irManager.hasIrEmitter();
        statusView.setText(hasIr
                ? "Denon AVR-1513  •  IR Ready (Sharp 38 kHz + Kaseikyo 37 kHz)"
                : "No IR Emitter Detected on Device");
        statusView.setTextColor(Color.parseColor(hasIr ? "#4ADE80" : "#F87171"));
        outer.addView(statusView);

        // Remote chassis mimicking RC-1170
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setBackground(makeBox(BG_BODY, 22, BORDER_BODY, 2));
        body.setPadding(dp(14), dp(16), dp(14), dp(18));
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        body.setLayoutParams(bodyLp);

        // 1. TOP POWER ROW (right-aligned red button)
        LinearLayout powerRow = new LinearLayout(this);
        powerRow.setOrientation(LinearLayout.HORIZONTAL);
        powerRow.setGravity(Gravity.CENTER_VERTICAL);
        powerRow.addView(makeIrStripSpacer());
        View powerSpacer = new View(this);
        powerSpacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 2f));
        powerRow.addView(powerSpacer);
        powerRow.addView(makeLabeledRectCell("POWER", "\u23FB", BTN_POWER, BTN_POWER_PRESS,
                null, TEXT_LIGHT, 52, 28, 6, CMD_POWER, true, "#F87171"));
        body.addView(powerRow);

        // 2. QUICK SELECT 1 - 4
        body.addView(makeBracketHeader("QUICK SELECT"));
        LinearLayout qsRow = new LinearLayout(this);
        qsRow.setOrientation(LinearLayout.HORIZONTAL);
        qsRow.addView(makePillCell("1", BTN_LIGHT, BTN_LIGHT_PRESS, BTN_LIGHT_BORDER, TEXT_DARK, 30, CMD_QS1));
        qsRow.addView(makePillCell("2", BTN_LIGHT, BTN_LIGHT_PRESS, BTN_LIGHT_BORDER, TEXT_DARK, 30, CMD_QS2));
        qsRow.addView(makePillCell("3", BTN_LIGHT, BTN_LIGHT_PRESS, BTN_LIGHT_BORDER, TEXT_DARK, 30, CMD_QS3));
        qsRow.addView(makePillCell("4", BTN_LIGHT, BTN_LIGHT_PRESS, BTN_LIGHT_BORDER, TEXT_DARK, 30, CMD_QS4));
        body.addView(qsRow);
        addVSpace(body, 10);

        // 3. INPUTS + TUNER 4-COLUMN MATRIX (matches RC-1170 photo row-for-row)
        LinearLayout row1 = makeEqualRow();
        row1.addView(makeRoundCell("CBL/SAT", "", BTN_LIGHT, BTN_LIGHT_PRESS, BTN_LIGHT_BORDER, TEXT_DARK, 46, CMD_CBL_SAT, true));
        row1.addView(makeRoundCell("DVD", "", BTN_LIGHT, BTN_LIGHT_PRESS, BTN_LIGHT_BORDER, TEXT_DARK, 46, CMD_DVD, true));
        row1.addView(makeRoundCell("MEMORY", "", BTN_DARK, BTN_DARK_PRESS, BTN_DARK_BORDER, TEXT_LIGHT, 38, CMD_MEMORY, true));
        row1.addView(makeRoundCell("BAND", "", BTN_DARK, BTN_DARK_PRESS, BTN_DARK_BORDER, TEXT_LIGHT, 38, CMD_BAND, true));
        body.addView(row1);

        LinearLayout row2 = makeEqualRow();
        row2.addView(makeRoundCell("Blu-ray", "", BTN_LIGHT, BTN_LIGHT_PRESS, BTN_LIGHT_BORDER, TEXT_DARK, 46, CMD_BLURAY, true));
        row2.addView(makeRoundCell("GAME", "", BTN_LIGHT, BTN_LIGHT_PRESS, BTN_LIGHT_BORDER, TEXT_DARK, 46, CMD_GAME, true));
        row2.addView(makeRoundCell("SHIFT", "", BTN_DARK, BTN_DARK_PRESS, BTN_DARK_BORDER, TEXT_LIGHT, 38, CMD_SHIFT, true));
        row2.addView(makeRoundCell("MODE", "", BTN_DARK, BTN_DARK_PRESS, BTN_DARK_BORDER, TEXT_LIGHT, 38, CMD_MODE, true));
        body.addView(row2);

        LinearLayout row3 = makeEqualRow();
        row3.addView(makeRoundCell("AUX", "", BTN_LIGHT, BTN_LIGHT_PRESS, BTN_LIGHT_BORDER, TEXT_DARK, 46, CMD_AUX, true));
        row3.addView(makeEmptyWeight(1f));
        row3.addView(makeRoundCell("", "+", BTN_DARK, BTN_DARK_PRESS, BTN_DARK_BORDER, TEXT_LIGHT, 38, CMD_CH_UP, true));
        row3.addView(makeRoundCell("", "+", BTN_DARK, BTN_DARK_PRESS, BTN_DARK_BORDER, TEXT_LIGHT, 38, CMD_TUNE_UP, true));
        body.addView(row3);

        // CHANNEL / TUNE middle labels
        LinearLayout chTuneLabels = makeEqualRow();
        chTuneLabels.addView(makeEmptyWeight(2f));
        chTuneLabels.addView(makeCenterLabel("CHANNEL", TEXT_LIGHT, 9));
        chTuneLabels.addView(makeCenterLabel("TUNE", TEXT_LIGHT, 9));
        body.addView(chTuneLabels);

        LinearLayout row4 = makeEqualRow();
        row4.addView(makeRoundCell("TV AUDIO", "", BTN_LIGHT, BTN_LIGHT_PRESS, BTN_LIGHT_BORDER, TEXT_DARK, 46, CMD_TV_AUDIO, true));
        row4.addView(makeRoundCell("TUNER", "", BTN_LIGHT, BTN_LIGHT_PRESS, BTN_LIGHT_BORDER, TEXT_DARK, 46, CMD_TUNER, true));
        row4.addView(makeRoundCell("", "\u2212", BTN_DARK, BTN_DARK_PRESS, BTN_DARK_BORDER, TEXT_LIGHT, 38, CMD_CH_DN, true));
        row4.addView(makeRoundCell("", "\u2212", BTN_DARK, BTN_DARK_PRESS, BTN_DARK_BORDER, TEXT_LIGHT, 38, CMD_TUNE_DN, true));
        body.addView(row4);

        addVSpace(body, 14);

        // 4. CH LEVEL / SLEEP / DIMMER / SEARCH
        LinearLayout utilRow = makeEqualRow();
        utilRow.addView(makeLabeledRectCell("CH LEVEL", "", BTN_DARK, BTN_DARK_PRESS,
                BTN_DARK_BORDER, TEXT_LIGHT, 0, 26, 6, CMD_CH_LEVEL, true, TEXT_LIGHT));
        utilRow.addView(makeLabeledRectCell("SLEEP", "", BTN_DARK, BTN_DARK_PRESS,
                BTN_DARK_BORDER, TEXT_LIGHT, 0, 26, 6, CMD_SLEEP, true, TEXT_LIGHT));
        utilRow.addView(makeLabeledRectCell("DIMMER", "", BTN_DARK, BTN_DARK_PRESS,
                BTN_DARK_BORDER, TEXT_LIGHT, 0, 26, 6, CMD_DIMMER, true, TEXT_LIGHT));
        utilRow.addView(makeLabeledRectCell("SEARCH", "", BTN_DARK, BTN_DARK_PRESS,
                BTN_DARK_BORDER, TEXT_LIGHT, 0, 26, 6, CMD_SEARCH, true, TEXT_LIGHT));
        body.addView(utilRow);

        addVSpace(body, 14);

        // 5. INFO / AUDIO / D-PAD / BACK / SETUP + VERTICAL VOLUME ROCKER
        LinearLayout navVolRow = new LinearLayout(this);
        navVolRow.setOrientation(LinearLayout.HORIZONTAL);
        navVolRow.setGravity(Gravity.CENTER_VERTICAL);

        // Left 3/4: Navigation cluster
        LinearLayout navCluster = new LinearLayout(this);
        navCluster.setOrientation(LinearLayout.VERTICAL);
        navCluster.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 3f));

        // INFO / AUDIO row
        LinearLayout topNav = new LinearLayout(this);
        topNav.setOrientation(LinearLayout.HORIZONTAL);
        topNav.addView(makeRoundCell("INFO", "", BTN_LIGHT, BTN_LIGHT_PRESS, BTN_LIGHT_BORDER, TEXT_DARK, 30, CMD_INFO, true));
        topNav.addView(makeEmptyWeight(1f));
        topNav.addView(makeRoundCell("AUDIO", "", BTN_LIGHT, BTN_LIGHT_PRESS, BTN_LIGHT_BORDER, TEXT_DARK, 30, CMD_AUDIO, true));
        navCluster.addView(topNav);

        // UP arrow row
        LinearLayout upRow = new LinearLayout(this);
        upRow.setOrientation(LinearLayout.HORIZONTAL);
        upRow.setGravity(Gravity.CENTER);
        upRow.addView(makeEmptyWeight(1f));
        upRow.addView(makeRawButton("\u25B2", BTN_LIGHT, BTN_LIGHT_PRESS, BTN_LIGHT_BORDER,
                TEXT_DARK, 54, 42, 20, 14, CMD_UP));
        upRow.addView(makeEmptyWeight(1f));
        navCluster.addView(upRow);

        // LEFT / ENTER / RIGHT row
        LinearLayout midRow = new LinearLayout(this);
        midRow.setOrientation(LinearLayout.HORIZONTAL);
        midRow.setGravity(Gravity.CENTER);
        midRow.addView(makeRawButton("\u25C0", BTN_LIGHT, BTN_LIGHT_PRESS, BTN_LIGHT_BORDER,
                TEXT_DARK, 44, 52, 20, 14, CMD_LEFT));
        midRow.addView(makeRawButton("ENTER", BTN_LIGHT, BTN_LIGHT_PRESS, BTN_LIGHT_BORDER,
                TEXT_DARK, 56, 56, 999, 10, CMD_ENTER));
        midRow.addView(makeRawButton("\u25B6", BTN_LIGHT, BTN_LIGHT_PRESS, BTN_LIGHT_BORDER,
                TEXT_DARK, 44, 52, 20, 14, CMD_RIGHT));
        navCluster.addView(midRow);

        // DOWN arrow row
        LinearLayout dnRow = new LinearLayout(this);
        dnRow.setOrientation(LinearLayout.HORIZONTAL);
        dnRow.setGravity(Gravity.CENTER);
        dnRow.addView(makeEmptyWeight(1f));
        dnRow.addView(makeRawButton("\u25BC", BTN_LIGHT, BTN_LIGHT_PRESS, BTN_LIGHT_BORDER,
                TEXT_DARK, 54, 42, 20, 14, CMD_DOWN));
        dnRow.addView(makeEmptyWeight(1f));
        navCluster.addView(dnRow);

        // BACK / SETUP row (label underneath)
        LinearLayout botNav = new LinearLayout(this);
        botNav.setOrientation(LinearLayout.HORIZONTAL);
        botNav.addView(makeRoundCell("BACK", "", BTN_LIGHT, BTN_LIGHT_PRESS, BTN_LIGHT_BORDER, TEXT_DARK, 30, CMD_BACK, false));
        botNav.addView(makeEmptyWeight(1f));
        botNav.addView(makeRoundCell("SETUP", "", BTN_LIGHT, BTN_LIGHT_PRESS, BTN_LIGHT_BORDER, TEXT_DARK, 30, CMD_SETUP, false));
        navCluster.addView(botNav);

        navVolRow.addView(navCluster);

        // Right 1/4: Vertical VOLUME rocker
        LinearLayout volCol = new LinearLayout(this);
        volCol.setOrientation(LinearLayout.VERTICAL);
        volCol.setGravity(Gravity.CENTER);
        volCol.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));

        LinearLayout volRocker = new LinearLayout(this);
        volRocker.setOrientation(LinearLayout.VERTICAL);
        volRocker.setGravity(Gravity.CENTER_HORIZONTAL);
        volRocker.setBackground(makeBox(BTN_LIGHT, 20, BTN_LIGHT_BORDER, 1));
        LinearLayout.LayoutParams volLp = new LinearLayout.LayoutParams(dp(58), dp(176));
        volRocker.setLayoutParams(volLp);

        Button volUp = makeRockerPart("\u25B2", TEXT_DARK, 18, CMD_VOL_UP, 20, 20, 0, 0);
        TextView volLabel = new TextView(this);
        volLabel.setText("VOLUME");
        volLabel.setTextColor(Color.parseColor(TEXT_DARK));
        volLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
        volLabel.setTypeface(Typeface.DEFAULT_BOLD);
        volLabel.setGravity(Gravity.CENTER);
        volLabel.setPadding(0, dp(4), 0, dp(4));
        Button volDn = makeRockerPart("\u25BC", TEXT_DARK, 18, CMD_VOL_DN, 0, 0, 20, 20);

        volRocker.addView(volUp, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        volRocker.addView(volLabel, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        volRocker.addView(volDn, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        volCol.addView(volRocker);
        navVolRow.addView(volCol);
        body.addView(navVolRow);

        addVSpace(body, 14);

        // 6. NIGHT / RESTORER / TONE / MUTE
        LinearLayout soundRow = makeEqualRow();
        soundRow.addView(makeLabeledRectCell("NIGHT", "", BTN_DARK, BTN_DARK_PRESS,
                BTN_DARK_BORDER, TEXT_LIGHT, 0, 32, 6, CMD_NIGHT, false, TEXT_LIGHT));
        soundRow.addView(makeLabeledRectCell("RESTORER", "", BTN_DARK, BTN_DARK_PRESS,
                BTN_DARK_BORDER, TEXT_LIGHT, 0, 32, 6, CMD_RESTORER, false, TEXT_LIGHT));
        soundRow.addView(makeLabeledRectCell("TONE", "", BTN_DARK, BTN_DARK_PRESS,
                BTN_DARK_BORDER, TEXT_LIGHT, 0, 32, 6, CMD_TONE, false, TEXT_LIGHT));
        soundRow.addView(makeLabeledRectCell("MUTE", "\uD83D\uDD07", BTN_LIGHT, BTN_LIGHT_PRESS,
                BTN_LIGHT_BORDER, TEXT_DARK, 0, 32, 6, CMD_MUTE, false, TEXT_LIGHT));
        body.addView(soundRow);

        addVSpace(body, 10);

        // 7. SURROUND ◀ ▶  &  AUDIO DELAY − +
        LinearLayout rockerRow = new LinearLayout(this);
        rockerRow.setOrientation(LinearLayout.HORIZONTAL);
        rockerRow.addView(makeSplitRocker("SURROUND", "\u25C0", CMD_SURR_PREV, "\u25B6", CMD_SURR_NEXT));
        rockerRow.addView(makeSplitRocker("AUDIO DELAY", "\u2212", CMD_DELAY_DN, "+", CMD_DELAY_UP));
        body.addView(rockerRow);

        // Model branding
        TextView brand = new TextView(this);
        brand.setText("RC-1170");
        brand.setTextColor(Color.parseColor("#CBD5E1"));
        brand.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        brand.setTypeface(Typeface.DEFAULT_BOLD);
        brand.setGravity(Gravity.CENTER);
        brand.setPadding(0, dp(20), 0, dp(4));
        body.addView(brand);

        outer.addView(body);

        // Collapsible drawer below remote for discrete/extra AVR-1513 codes & protocol toggle
        buildExtraDrawer(outer);

        setContentView(scroll);
    }

    private void buildExtraDrawer(LinearLayout outer) {
        final LinearLayout drawer = new LinearLayout(this);
        drawer.setOrientation(LinearLayout.VERTICAL);
        drawer.setBackground(makeBox("#16181D", 14, "#2B2F36", 1));
        drawer.setPadding(dp(10), dp(10), dp(10), dp(12));
        drawer.setVisibility(View.GONE);

        final Button toggleBtn = new Button(this);
        toggleBtn.setText("\u25B8 Extra AVR-1513 Codes & Protocol Switch");
        toggleBtn.setTextColor(Color.parseColor(TEXT_DIM));
        toggleBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        toggleBtn.setAllCaps(false);
        toggleBtn.setBackground(makeButtonBg("#16181D", "#22252C", "#2B2F36", 10));
        toggleBtn.setStateListAnimator(null);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(38));
        tLp.setMargins(0, dp(14), 0, dp(6));
        toggleBtn.setLayoutParams(tLp);
        toggleBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean open = drawer.getVisibility() == View.VISIBLE;
                drawer.setVisibility(open ? View.GONE : View.VISIBLE);
                toggleBtn.setText((open ? "\u25B8 " : "\u25BE ") + "Extra AVR-1513 Codes & Protocol Switch");
            }
        });
        outer.addView(toggleBtn);

        // Protocol switch for dual-coded keys
        final Button protoBtn = new Button(this);
        protoBtn.setText("Dual Keys Protocol: Sharp 15-bit (tap for Kaseikyo 48-bit)");
        protoBtn.setTextColor(Color.WHITE);
        protoBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        protoBtn.setAllCaps(false);
        protoBtn.setBackground(makeButtonBg("#1E3A8A", "#1D4ED8", null, 8));
        protoBtn.setStateListAnimator(null);
        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(40));
        pLp.setMargins(dp(2), dp(2), dp(2), dp(8));
        protoBtn.setLayoutParams(pLp);
        protoBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                preferKaseikyoForDual = !preferKaseikyoForDual;
                protoBtn.setText(preferKaseikyoForDual
                        ? "Dual Keys Protocol: Kaseikyo 48-bit (tap for Sharp)"
                        : "Dual Keys Protocol: Sharp 15-bit (tap for Kaseikyo 48-bit)");
                protoBtn.setBackground(makeButtonBg(
                        preferKaseikyoForDual ? "#0F766E" : "#1E3A8A", "#2563EB", null, 8));
                statusView.setText("Dual-coded keys now send: "
                        + (preferKaseikyoForDual ? "Kaseikyo 48-bit (37 kHz)" : "Sharp 15-bit (38 kHz)"));
                statusView.setTextColor(Color.parseColor("#FBBF24"));
            }
        });
        drawer.addView(protoBtn);

        // Power / Option / Sound Modes
        drawer.addView(makeExtraLabel("DISCRETE POWER & MENU"));
        drawer.addView(makeExtraRow(
                makeExtraBtn("PWR ON", "#166534", CMD_PWR_ON),
                makeExtraBtn("PWR OFF", "#7F1D1D", CMD_PWR_OFF),
                makeExtraBtn("OPTION", "#334155", CMD_OPTION),
                makeExtraBtn("STATUS", "#334155", CMD_STATUS)
        ));

        drawer.addView(makeExtraLabel("SOUND & TONE EXTRAS"));
        drawer.addView(makeExtraRow(
                makeExtraBtn("STANDARD", "#3F3F46", CMD_STANDARD),
                makeExtraBtn("STEREO", "#3F3F46", CMD_STEREO),
                makeExtraBtn("DIRECT", "#3F3F46", CMD_DIRECT),
                makeExtraBtn("M-CH ST", "#3F3F46", CMD_MCH_ST)
        ));
        drawer.addView(makeExtraRow(
                makeExtraBtn("INPUT MODE", "#3F3F46", CMD_INPUT_MODE),
                makeExtraBtn("TEST TONE", "#3F3F46", CMD_TEST_TONE),
                makeExtraBtn("DYN EQ", "#3F3F46", CMD_DYN_EQ),
                makeExtraBtn("DYN VOL", "#3F3F46", CMD_DYN_VOL)
        ));
        drawer.addView(makeExtraRow(
                makeExtraBtn("TONE ON", "#3F3F46", CMD_TONE_ON),
                makeExtraBtn("TONE OFF", "#3F3F46", CMD_TONE_OFF),
                makeExtraBtn("DELAY MODE", "#3F3F46", CMD_DELAY_MODE)
        ));

        // Direct speaker trim via Kaseikyo 48-bit
        drawer.addView(makeExtraLabel("DIRECT CHANNEL LEVELS (KASEIKYO 48-BIT)"));
        drawer.addView(makeExtraRow(
                makeExtraBtn("FL -", "#27272A", CMD_K_FL_DN),
                makeExtraBtn("FL +", "#27272A", CMD_K_FL_UP),
                makeExtraBtn("FR -", "#27272A", CMD_K_FR_DN),
                makeExtraBtn("FR +", "#27272A", CMD_K_FR_UP)
        ));
        drawer.addView(makeExtraRow(
                makeExtraBtn("C -", "#27272A", CMD_K_C_DN),
                makeExtraBtn("C +", "#27272A", CMD_K_C_UP),
                makeExtraBtn("SW -", "#27272A", CMD_K_SW_DN),
                makeExtraBtn("SW +", "#27272A", CMD_K_SW_UP)
        ));
        drawer.addView(makeExtraRow(
                makeExtraBtn("SL -", "#27272A", CMD_K_SL_DN),
                makeExtraBtn("SL +", "#27272A", CMD_K_SL_UP),
                makeExtraBtn("SR -", "#27272A", CMD_K_SR_DN),
                makeExtraBtn("SR +", "#27272A", CMD_K_SR_UP)
        ));

        outer.addView(drawer);
    }

    // ==================== IR TRANSMISSION ====================

    private void transmitCommand(IrCmd cmd) {
        if (irManager == null || !irManager.hasIrEmitter()) {
            statusView.setText("Cannot transmit: no IR emitter found");
            statusView.setTextColor(Color.parseColor("#F87171"));
            return;
        }
        try {
            boolean useKaseikyo = cmd.hasKaseikyo() && (!cmd.hasSharp() || preferKaseikyoForDual);
            int carrier;
            int[] pattern;
            String info;
            if (useKaseikyo) {
                carrier = resolveCarrier(KASEIKYO_CARRIER_HZ);
                pattern = buildDenonKaseikyoPattern(cmd.kData, K_GENRE1_MAIN, K_GENRE2_MAIN, K_REMOTE_ID_1);
                info = "Sent: " + cmd.label + "  •  K48 " + cmd.refKaseikyo + " (" + (carrier / 1000) + " kHz)";
            } else {
                carrier = resolveCarrier(SHARP_CARRIER_HZ);
                pattern = buildDenonSharpPattern(cmd.addr5, cmd.ext2, cmd.data6);
                info = "Sent: " + cmd.label + "  •  Sharp " + cmd.refSharp + " (" + (carrier / 1000) + " kHz)";
            }
            irManager.transmit(carrier, pattern);
            statusView.setText(info);
            statusView.setTextColor(Color.parseColor("#60A5FA"));
        } catch (Exception e) {
            statusView.setText("TX Error: " + e.getMessage());
            statusView.setTextColor(Color.parseColor("#F87171"));
        }
    }

    private int resolveCarrier(int preferredHz) {
        try {
            ConsumerIrManager.CarrierFrequencyRange[] ranges = irManager.getCarrierFrequencies();
            if (ranges != null) {
                int closest = preferredHz;
                int minDiff = Integer.MAX_VALUE;
                for (ConsumerIrManager.CarrierFrequencyRange r : ranges) {
                    int lo = r.getMinFrequency();
                    int hi = r.getMaxFrequency();
                    if (preferredHz >= lo && preferredHz <= hi) {
                        return preferredHz;
                    }
                    int diffLo = Math.abs(preferredHz - lo);
                    if (diffLo < minDiff) {
                        minDiff = diffLo;
                        closest = lo;
                    }
                    int diffHi = Math.abs(preferredHz - hi);
                    if (diffHi < minDiff) {
                        minDiff = diffHi;
                        closest = hi;
                    }
                }
                return closest;
            }
        } catch (Exception ignored) {
        }
        return preferredHz;
    }

    // Denon Sharp 15-bit: normal -> inverted -> normal (96 ints)
    private int[] buildDenonSharpPattern(String addr5, String ext2, String data6) {
        String normalFrame = addr5 + data6 + ext2 + "00";
        String invertedFrame = addr5 + invertBits(data6) + invertBits(ext2) + "11";
        String[] frames = new String[]{normalFrame, invertedFrame, normalFrame};

        int[] pattern = new int[frames.length * (15 * 2 + 2)];
        int idx = 0;
        for (String frame : frames) {
            for (int i = 0; i < 15; i++) {
                pattern[idx++] = S_MARK_US;
                pattern[idx++] = (frame.charAt(i) == '1') ? S_SPACE_ONE_US : S_SPACE_ZERO_US;
            }
            pattern[idx++] = S_MARK_US;
            pattern[idx++] = S_FRAME_GAP_US;
        }
        return pattern;
    }

    // Denon Kaseikyo 48-bit: LSB-first per byte, XOR parity on bytes 3..5, 2 frames (200 ints)
    private int[] buildDenonKaseikyoPattern(int data10, int genre1, int genre2, int idBits) {
        int b0 = 0x54; // 00101010 LSB-first
        int b1 = 0x32; // 01001100 LSB-first
        int b2 = (genre1 & 0x0F) << 4;
        int b3 = ((data10 & 0x0F) << 4) | (genre2 & 0x0F);
        int b4 = ((idBits & 0x03) << 6) | ((data10 >> 4) & 0x3F);
        int b5 = (b2 ^ b3 ^ b4) & 0xFF;

        int[] bytes = new int[]{b0, b1, b2, b3, b4, b5};
        int frames = 2;
        int[] pattern = new int[frames * (2 + 48 * 2 + 2)];
        int idx = 0;

        for (int f = 0; f < frames; f++) {
            pattern[idx++] = K_HEADER_MARK_US;
            pattern[idx++] = K_HEADER_SPACE_US;
            for (int val : bytes) {
                for (int bit = 0; bit < 8; bit++) {
                    pattern[idx++] = K_BIT_MARK_US;
                    pattern[idx++] = (((val >> bit) & 1) == 1) ? K_SPACE_ONE_US : K_SPACE_ZERO_US;
                }
            }
            pattern[idx++] = K_BIT_MARK_US;
            pattern[idx++] = K_FRAME_GAP_US;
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

    // ==================== UI HELPERS ====================

    private View makeIrStripSpacer() {
        View line = new View(this);
        line.setBackgroundColor(Color.parseColor("#111216"));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(3), 1f);
        lp.setMargins(dp(4), dp(14), dp(4), 0);
        line.setLayoutParams(lp);
        return line;
    }

    private LinearLayout makeBracketHeader(String title) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(4), dp(10), dp(4), dp(4));

        View left = new View(this);
        left.setBackgroundColor(Color.parseColor("#6B7280"));
        left.setLayoutParams(new LinearLayout.LayoutParams(0, dp(1), 1f));

        TextView tv = new TextView(this);
        tv.setText("  " + title + "  ");
        tv.setTextColor(Color.parseColor(TEXT_LIGHT));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        tv.setTypeface(Typeface.DEFAULT_BOLD);

        View right = new View(this);
        right.setBackgroundColor(Color.parseColor("#6B7280"));
        right.setLayoutParams(new LinearLayout.LayoutParams(0, dp(1), 1f));

        row.addView(left);
        row.addView(tv);
        row.addView(right);
        return row;
    }

    private LinearLayout makeEqualRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    private View makePillCell(String text, String bg, String press, String stroke,
                              String textColor, int heightDp, final IrCmd cmd) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(Color.parseColor(textColor));
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setAllCaps(false);
        b.setPadding(0, 0, 0, 0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setStateListAnimator(null);
        b.setBackground(makeButtonBg(bg, press, stroke, 6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(heightDp), 1f);
        lp.setMargins(dp(4), dp(2), dp(4), dp(2));
        b.setLayoutParams(lp);
        attachClick(b, cmd);
        return b;
    }

    private LinearLayout makeRoundCell(String label, String btnText, String bg, String press,
                                       String stroke, String textColor, int sizeDp,
                                       IrCmd cmd, boolean labelAbove) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setPadding(dp(2), dp(4), dp(2), dp(4));
        cell.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Button b = new Button(this);
        b.setText(btnText);
        b.setTextColor(Color.parseColor(textColor));
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, btnText.length() == 1 ? 16 : 10);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setAllCaps(false);
        b.setPadding(0, 0, 0, 0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setStateListAnimator(null);
        b.setBackground(makeButtonBg(bg, press, stroke, 999));
        b.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));
        attachClick(b, cmd);

        TextView tv = null;
        if (!label.isEmpty()) {
            tv = new TextView(this);
            tv.setText(label);
            tv.setTextColor(Color.parseColor(TEXT_LIGHT));
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
            tv.setTypeface(Typeface.DEFAULT_BOLD);
            tv.setGravity(Gravity.CENTER);
            tv.setPadding(0, dp(labelAbove ? 0 : 3), 0, dp(labelAbove ? 3 : 0));
        }

        if (labelAbove && tv != null) {
            cell.addView(tv);
        }
        cell.addView(b);
        if (!labelAbove && tv != null) {
            cell.addView(tv);
        }
        return cell;
    }

    private LinearLayout makeLabeledRectCell(String label, String btnText, String bg, String press,
                                             String stroke, String btnTextColor, int widthDp,
                                             int heightDp, int radiusDp, IrCmd cmd,
                                             boolean labelAbove, String labelColor) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setPadding(dp(3), dp(2), dp(3), dp(2));
        cell.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Button b = new Button(this);
        b.setText(btnText);
        b.setTextColor(Color.parseColor(btnTextColor));
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        b.setAllCaps(false);
        b.setPadding(0, 0, 0, 0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setStateListAnimator(null);
        b.setBackground(makeButtonBg(bg, press, stroke, radiusDp));
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                widthDp > 0 ? dp(widthDp) : LinearLayout.LayoutParams.MATCH_PARENT, dp(heightDp));
        b.setLayoutParams(bLp);
        attachClick(b, cmd);

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(Color.parseColor(labelColor));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(0, dp(labelAbove ? 0 : 4), 0, dp(labelAbove ? 4 : 0));

        if (labelAbove) {
            cell.addView(tv);
            cell.addView(b);
        } else {
            cell.addView(b);
            cell.addView(tv);
        }
        return cell;
    }

    private Button makeRawButton(String text, String bg, String press, String stroke,
                                 String textColor, int wDp, int hDp, int radiusDp,
                                 int textSp, IrCmd cmd) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(Color.parseColor(textColor));
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSp);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setAllCaps(false);
        b.setPadding(0, 0, 0, 0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setStateListAnimator(null);
        b.setBackground(makeButtonBg(bg, press, stroke, radiusDp));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(wDp), dp(hDp));
        lp.setMargins(dp(4), dp(4), dp(4), dp(4));
        b.setLayoutParams(lp);
        attachClick(b, cmd);
        return b;
    }

    private Button makeRockerPart(String text, String textColor, int textSp, IrCmd cmd,
                                  int tl, int tr, int bl, int br) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(Color.parseColor(textColor));
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSp);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setAllCaps(false);
        b.setPadding(0, 0, 0, 0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setStateListAnimator(null);

        StateListDrawable sld = new StateListDrawable();
        GradientDrawable pressed = new GradientDrawable();
        pressed.setColor(Color.parseColor(BTN_LIGHT_PRESS));
        pressed.setCornerRadii(new float[]{
                dp(tl), dp(tl), dp(tr), dp(tr), dp(br), dp(br), dp(bl), dp(bl)
        });
        GradientDrawable normal = new GradientDrawable();
        normal.setColor(Color.TRANSPARENT);
        sld.addState(new int[]{android.R.attr.state_pressed}, pressed);
        sld.addState(new int[]{}, normal);
        b.setBackground(sld);
        attachClick(b, cmd);
        return b;
    }

    private LinearLayout makeSplitRocker(String label, String leftText, IrCmd leftCmd,
                                         String rightText, IrCmd rightCmd) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setGravity(Gravity.CENTER_HORIZONTAL);
        wrap.setPadding(dp(4), dp(4), dp(4), dp(0));
        wrap.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout pair = new LinearLayout(this);
        pair.setOrientation(LinearLayout.HORIZONTAL);
        pair.setBackground(makeBox(BTN_DARK, 8, BTN_DARK_BORDER, 1));
        pair.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(36)));

        Button l = makeSplitHalf(leftText, leftCmd, 8, 0, 0, 8);
        View divider = new View(this);
        divider.setBackgroundColor(Color.parseColor("#111216"));
        divider.setLayoutParams(new LinearLayout.LayoutParams(dp(1), LinearLayout.LayoutParams.MATCH_PARENT));
        Button r = makeSplitHalf(rightText, rightCmd, 0, 8, 8, 0);

        pair.addView(l, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        pair.addView(divider);
        pair.addView(r, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(Color.parseColor(TEXT_LIGHT));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(0, dp(4), 0, 0);

        wrap.addView(pair);
        wrap.addView(tv);
        return wrap;
    }

    private Button makeSplitHalf(String text, IrCmd cmd, int tl, int tr, int br, int bl) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(Color.parseColor(TEXT_LIGHT));
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setAllCaps(false);
        b.setPadding(0, 0, 0, 0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setStateListAnimator(null);

        StateListDrawable sld = new StateListDrawable();
        GradientDrawable pressed = new GradientDrawable();
        pressed.setColor(Color.parseColor(BTN_DARK_PRESS));
        pressed.setCornerRadii(new float[]{
                dp(tl), dp(tl), dp(tr), dp(tr), dp(br), dp(br), dp(bl), dp(bl)
        });
        GradientDrawable normal = new GradientDrawable();
        normal.setColor(Color.TRANSPARENT);
        sld.addState(new int[]{android.R.attr.state_pressed}, pressed);
        sld.addState(new int[]{}, normal);
        b.setBackground(sld);
        attachClick(b, cmd);
        return b;
    }

    private TextView makeExtraLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.parseColor(TEXT_DIM));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(dp(4), dp(8), dp(4), dp(3));
        return tv;
    }

    private LinearLayout makeExtraRow(Button... buttons) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (Button b : buttons) {
            row.addView(b);
        }
        return row;
    }

    private Button makeExtraBtn(String label, String hex, IrCmd cmd) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(Color.WHITE);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        b.setAllCaps(false);
        b.setPadding(dp(2), dp(2), dp(2), dp(2));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setStateListAnimator(null);
        b.setBackground(makeButtonBg(hex, "#4B5563", null, 8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        lp.setMargins(dp(3), dp(3), dp(3), dp(3));
        b.setLayoutParams(lp);
        attachClick(b, cmd);
        return b;
    }

    private TextView makeCenterLabel(String text, String colorHex, int sp) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.parseColor(colorHex));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        return tv;
    }

    private View makeEmptyWeight(float weight) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(0, 1, weight));
        return v;
    }

    private void addVSpace(LinearLayout parent, int heightDp) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(heightDp)));
        parent.addView(v);
    }

    private void attachClick(View v, final IrCmd cmd) {
        v.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                transmitCommand(cmd);
            }
        });
    }

    private GradientDrawable makeBox(String fillHex, int radiusDp, String strokeHex, int strokeDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.parseColor(fillHex));
        gd.setCornerRadius(dp(radiusDp));
        if (strokeHex != null && strokeDp > 0) {
            gd.setStroke(dp(strokeDp), Color.parseColor(strokeHex));
        }
        return gd;
    }

    private StateListDrawable makeButtonBg(String normalHex, String pressedHex, String strokeHex, int radiusDp) {
        StateListDrawable sld = new StateListDrawable();
        GradientDrawable pressed = new GradientDrawable();
        pressed.setColor(Color.parseColor(pressedHex));
        pressed.setCornerRadius(dp(radiusDp));
        if (strokeHex != null) {
            pressed.setStroke(dp(1), Color.parseColor(strokeHex));
        }
        GradientDrawable normal = new GradientDrawable();
        normal.setColor(Color.parseColor(normalHex));
        normal.setCornerRadius(dp(radiusDp));
        if (strokeHex != null) {
            normal.setStroke(dp(1), Color.parseColor(strokeHex));
        }
        sld.addState(new int[]{android.R.attr.state_pressed}, pressed);
        sld.addState(new int[]{}, normal);
        return sld;
    }

    private int dp(int value) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics());
    }
}
