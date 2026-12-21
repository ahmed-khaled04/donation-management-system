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
    private Command command;
    private final Deque<Command> undoStack = new ArrayDeque<>();
    private final Deque<Command> redoStack = new ArrayDeque<>();

    public void setCommand(Command c) {
        command = c;
    }

    /** Runs the command that was set. If it throws, nothing is remembered. */
    public void executeCommand() {
        if (command == null) {
            throw new IllegalStateException("No command was set.");
        }
        command.execute();
        undoStack.push(command);
        redoStack.clear();
        command = null;
    }

    /** Returns false when there is nothing to undo. */
    public boolean undoButtonWasPushed() {
        if (undoStack.isEmpty()) {
            return false;
        }
        Command last = undoStack.pop();
        last.undo();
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
