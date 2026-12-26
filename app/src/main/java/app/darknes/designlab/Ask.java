package app.darknes.designlab;

import android.app.AlertDialog;
import android.content.Context;

/** An alert whose words and touch response are handled like the rest of the app. */
final class Ask extends AlertDialog.Builder {
    Ask(Context c) { super(c); }
    Ask(Context c, int theme) { super(c, theme); }

    private String named = "";

    @Override public AlertDialog.Builder setTitle(CharSequence title) {
        if (title != null) named = title.toString();
        if (title != null) setCustomTitle(Dress.header(getContext(), title.toString()));
        return this;
    }

    @Override public AlertDialog.Builder setTitle(int title) { return setTitle(getContext().getText(title)); }

    @Override public AlertDialog show() {
        AlertDialog d = super.show();
        Dress.on(d, named);
        Press.watch(d.getWindow());
        return d;
    }
}
