package impacthub.command;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * The invoker (like the remote control in the lecture): it is given a command, runs it and remembers it
 * so it can be undone and redone. Stub for Yousef (Phase 2: Command).
 */
public class CommandInvoker {
    private static final Command NO_COMMAND = new NoCommand();

    private Command command = NO_COMMAND;
    private final Deque<Command> undoStack = new ArrayDeque<>();
    private final Deque<Command> redoStack = new ArrayDeque<>();

    public void setCommand(Command c) {
        command = c == null ? NO_COMMAND : c;
    }

    /** Runs the selected action, if any, and records it only after it succeeds. */
    public void executeCommand() {
        Command selected = command;
        if (selected instanceof NoCommand) {
            return;
        }
        selected.execute();
        undoStack.push(selected);
        redoStack.clear();
        command = NO_COMMAND;
    }

    /** Returns false when there is nothing to undo. */
    public boolean undoButtonWasPushed() {
        if (undoStack.isEmpty()) {
            return false;
        }
        Command last = undoStack.peek();
        last.undo();
        undoStack.pop();
        redoStack.push(last);
        return true;
    }

    /** Returns false when there is nothing to redo. */
    public boolean redoButtonWasPushed() {
        if (redoStack.isEmpty()) {
            return false;
        }
        Command next = redoStack.pop();
        next.execute();
        undoStack.push(next);
        return true;
    }

    /** The commands that can be undone, most recent first. */
    public List<Command> getHistory() {
        return new ArrayList<>(undoStack);
    }
}
