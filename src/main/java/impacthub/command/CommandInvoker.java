package impacthub.command;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Runs the selected command and manages its undo and redo history.
 * Updates history only after a command operation succeeds.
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
        Command next = redoStack.peek();
        next.execute();
        redoStack.pop();
        undoStack.push(next);
        return true;
    }

    /**
     * Drops the most recent command from the history without undoing it, so a command that can no longer
     * be undone does not block the older ones. Returns false when there is nothing to skip.
     */
    public boolean skipUndo() {
        return undoStack.poll() != null;
    }

    /** The commands that can be undone, most recent first. */
    public List<Command> getHistory() {
        return new ArrayList<>(undoStack);
    }
}
