package app.darknes.designlab;

import java.util.ArrayDeque;
import java.util.ArrayList;

final class Page {
    static final int SIZE = 1080;
    ArrayList<Layer> layers = new ArrayList<>();
    int w = SIZE, h = SIZE;
    String name = "";                   // empty: "Tuval N"
    int[] bg = {Theme.paper()};                 // the chosen colour's own paper
    private final ArrayDeque<State> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();

    private static final class State {
        final ArrayList<Layer> layers = new ArrayList<>();
        final int[] bg;
        final int w, h;
        State(Page p) { for (Layer l : p.layers) layers.add(l.copy()); bg = p.bg == null ? null : p.bg.clone(); w = p.w; h = p.h; }
    }

    /** Call before every change. */
    void snapshot() {
        undo.push(new State(this));
        if (undo.size() > 40) undo.removeLast();
        redo.clear();
    }
    private void restore(State s) { layers = s.layers; bg = s.bg; w = s.w; h = s.h; }
    boolean canUndo() { return !undo.isEmpty(); }
    boolean canRedo() { return !redo.isEmpty(); }
    void undo() { if (canUndo()) { redo.push(new State(this)); restore(undo.pop()); } }
    void redo() { if (canRedo()) { undo.push(new State(this)); restore(redo.pop()); } }
}
