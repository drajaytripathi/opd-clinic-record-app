package com.vinyasvastha.opdrecord;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.net.URLEncoder;

final class UnlockScreen {

    private static final String REDEEM_BASE = "https://play.google.com/redeem?code=";
    private static final String NGO_URL = "https://vinyasvastha.github.io";

    private final Activity host;
    private final Billing billing;

    UnlockScreen(Activity host, Billing billing) {
        this.host = host;
        this.billing = billing;
    }

    void show(Licence.State state, Integer daysLeft, boolean pending) {
        LinearLayout root = new LinearLayout(host);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);
        root.setPadding(dp(20), dp(24), dp(20), dp(24));

        ScrollView scroll = new ScrollView(host);
        LinearLayout box = new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(box);

        TextView title = text("Unlock OPD Clinic Record", 22, true);
        title.setTextColor(Color.rgb(10, 37, 64));
        box.addView(title);

        box.addView(text(
                "One-time purchase, no subscription. Unlocks every feature forever "
                        + "on this Google account, with no further need for the internet.", 15, false));

        String price = billing.priceText();
        TextView priceLine = text(
                pending ? "Your payment is being processed."
                        : (price != null ? "Price: " + price : "Price: shown by Google Play"),
                18, true);
        priceLine.setTextColor(Color.rgb(0, 137, 123));
        priceLine.setPadding(0, dp(14), 0, 0);
        box.addView(priceLine);

        Button unlock = button("Unlock - " + (price != null ? price : "see Play"));
        unlock.setBackgroundColor(Color.rgb(0, 137, 123));
        unlock.setTextColor(Color.WHITE);
        unlock.setOnClickListener(v -> billing.launch());
        box.addView(unlock, block());

        Button restore = button("Restore purchase");
        restore.setOnClickListener(v -> billing.onResume());
        box.addView(restore, block());

        box.addView(text("You can also redeem a promo code from Google Play:", 14, false));

        EditText code = new EditText(host);
        code.setHint("Promo code (optional)");
        code.setSingleLine();
        box.addView(code, block());

        Button redeem = button("Open Google Play redeem page");
        redeem.setOnClickListener(v -> openRedeem(code.getText().toString().trim()));
        box.addView(redeem, block());

        TextView ngoHeader = text("Vinyasvastha Foundation", 16, true);
        ngoHeader.setTextColor(Color.rgb(10, 37, 64));
        ngoHeader.setPadding(0, dp(18), 0, 0);
        box.addView(ngoHeader);

        TextView ngoText = text(
                "Your licence money goes as a donation to the Vinyasvastha Foundation "
                        + "to support our social health initiatives and assistive tools.\n\n"
                        + "Learn more or donate directly at our website:", 14, false);
        box.addView(ngoText);

        Button ngoLink = button("Visit vinyasvastha.github.io");
        ngoLink.setOnClickListener(v -> {
            try {
                Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(NGO_URL));
                host.startActivity(browserIntent);
            } catch (Exception e) {
                Toast.makeText(host, "Could not open browser", Toast.LENGTH_SHORT).show();
            }
        });
        box.addView(ngoLink, block());

        if (state != Licence.State.READ_ONLY) {
            Button back = button("Back to OPD App");
            back.setOnClickListener(v -> {
                if (host instanceof OpdActivity) {
                    ((OpdActivity) host).notifyLicenceState();
                    host.recreate();
                }
            });
            box.addView(back, block());
        }

        root.addView(scroll);
        host.setContentView(root);
    }

    private void openRedeem(String code) {
        try {
            String url = code.isEmpty() ? "https://play.google.com/redeem"
                    : REDEEM_BASE + URLEncoder.encode(code, "UTF-8");
            host.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            Toast.makeText(host, "Could not open Play Store", Toast.LENGTH_SHORT).show();
        }
    }

    private TextView text(String s, int sp, boolean bold) {
        TextView v = new TextView(host);
        v.setText(s);
        v.setTextSize(sp);
        v.setTextColor(Color.DKGRAY);
        if (bold) v.setTypeface(null, android.graphics.Typeface.BOLD);
        v.setPadding(0, dp(8), 0, 0);
        return v;
    }

    private Button button(String label) {
        Button b = new Button(host);
        b.setText(label);
        b.setAllCaps(false);
        return b;
    }

    private LinearLayout.LayoutParams block() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        return lp;
    }

    private int dp(int v) {
        return (int) (v * host.getResources().getDisplayMetrics().density);
    }
}
