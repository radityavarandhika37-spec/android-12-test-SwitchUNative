package dev.peanuts.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.view.KeyEvent;
import android.widget.Toast;

import dev.nxnative.android.FastForward;

/**
 * SWITCHU: Settings › Controls › Fast forward (dev.nxnative.android.FastForward): the player's button for it, set up by pressing it as the Quick menu button is,
 * and the speed. The game's process reads them at its start; the quick menu changes the speed while it runs.
 */
public final class FastForwardUi {
    private FastForwardUi() {}

    public static String keyLabel(Activity a) {
        int k = FastForward.key(a);
        return k == 0 ? "Not set: the game menu and the quick menu have Fast forward" : QuickButton.name(k) + (FastForward.hold(a) ? ": hold it" : ": press it to turn fast forward on or off");
    }

    public static String speedLabel(Activity a) { return FastForward.label(FastForward.speed(a)) + " the game's normal speed"; }

    public static void keyRow(Activity a, Runnable done) {
        int k = FastForward.key(a);
        if (k == 0) { setUp(a, done); return; }
        new AlertDialog.Builder(a)
                .setTitle("Fast forward button: " + QuickButton.name(k))
                .setItems(new CharSequence[] {"Change the button", "Remove it"}, (d, w) -> {
                    if (w == 0) setUp(a, done);
                    else { FastForward.key(a, 0); if (done != null) done.run(); }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    public static void speedRow(Activity a, Runnable done) {
        int[] s = FastForward.SPEEDS; CharSequence[] names = new CharSequence[s.length]; int cur = 0;
        for (int i = 0; i < s.length; i++) { names[i] = FastForward.label(s[i]); if (s[i] == FastForward.speed(a)) cur = i; }
        new AlertDialog.Builder(a)
                .setTitle("Fast forward speed")
                .setSingleChoiceItems(names, cur, (d, w) -> { FastForward.speed(a, s[w]); d.dismiss(); if (done != null) done.run(); })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private static void setUp(Activity a, Runnable done) {
        AlertDialog d = new AlertDialog.Builder(a)
                .setTitle("Press a button")
                .setMessage("Press the button on your controller that should fast-forward a game. Back cancels.")
                .setNegativeButton("Cancel", null)
                .create();
        d.setOnKeyListener((dlg, k, e) -> {
            if (k == KeyEvent.KEYCODE_BACK || !QuickButton.fromController(e)) return false;
            if (e.getAction() != KeyEvent.ACTION_DOWN || e.getRepeatCount() > 0) return true;
            String no = QuickButton.refused(k);
            if (no == null && k == dev.peanuts.PeanutsPrefs.quickKey(a)) no = "That button opens the quick menu.";
            if (no != null) { d.setMessage(no + " Press another button, or Back to cancel."); return true; }
            d.dismiss();
            if (QuickButton.games(k)) warn(a, k, done); else take(a, k, done);
            return true;
        });
        d.show();
    }

    private static void warn(Activity a, int k, Runnable done) {
        new AlertDialog.Builder(a)
                .setTitle(QuickButton.name(k) + " is a button games use")
                .setMessage("While it fast-forwards, the game no longer gets this button. A button games leave free, such as an extra button on the back of the controller, is better.")
                .setPositiveButton("Use it anyway", (x, w) -> take(a, k, done))
                .setNegativeButton("Pick another", (x, w) -> setUp(a, done))
                .show();
    }

    private static void take(Activity a, int k, Runnable done) {
        FastForward.key(a, k);
        Toast.makeText(a, QuickButton.name(k) + " now fast-forwards a game", Toast.LENGTH_SHORT).show();
        if (done != null) done.run();
    }
}
