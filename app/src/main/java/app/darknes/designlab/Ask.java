package app.darknes.designlab;

import android.app.AlertDialog;
import android.content.Context;

/** An alert whose words and touch response are handled like the rest of the app. */
final class Ask extends AlertDialog.Builder {
    Ask(Context c) { super(c); }
    Ask(Context c, int theme) { super(c, theme); }

    @Override public AlertDialog show() {
        AlertDialog d = super.show();
        Press.watch(d.getWindow());
        return d;
    }
}
