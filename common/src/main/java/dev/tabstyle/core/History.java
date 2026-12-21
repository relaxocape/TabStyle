package dev.tabstyle.core;

import java.util.ArrayList;
import java.util.List;

/** Undo and redo over saved snapshots. */
public final class History {
    private static final int LIMIT = 100;
    private final List<String> states = new ArrayList<>();
    private int cursor = -1;

    public void push(String state) {
        if (cursor >= 0 && states.get(cursor).equals(state)) {
            return;
        }
        while (states.size() > cursor + 1) {
            states.remove(states.size() - 1);
        }
        states.add(state);
        if (states.size() > LIMIT) {
            states.remove(0);
        }
        cursor = states.size() - 1;
    }

    public boolean canUndo() {
        return cursor > 0;
    }

    public boolean canRedo() {
        return cursor < states.size() - 1;
    }

    public String undo() {
        return canUndo() ? states.get(--cursor) : null;
    }

    public String redo() {
        return canRedo() ? states.get(++cursor) : null;
    }
}
